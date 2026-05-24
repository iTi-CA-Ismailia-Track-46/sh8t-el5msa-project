import "dotenv/config";
import express, {
  type Request,
  type Response,
  type NextFunction,
} from "express";
import { App } from "@octokit/app";
import { Webhooks } from "@octokit/webhooks";
import fs from "fs";
import pino from "pino";
import { randomUUID } from "crypto";
import { Octokit } from "@octokit/core";
import { paginateRest } from "@octokit/plugin-paginate-rest";

const CORRELATION_ID_HEADER = "x-correlation-id";
const REQUEST_ID_HEADER = "x-request-id";
const SERVICE_NAME = "github-apps-webhook";
const LOG_FORMAT = (
  process.env.LOG_FORMAT ??
  (process.env.NODE_ENV === "production" ? "json" : "pretty")
).toLowerCase();

const logger = pino({
  level: process.env.LOG_LEVEL ?? "info",
  messageKey: "message",
  base: {
    "@version": "1",
    service: SERVICE_NAME,
    version: process.env.npm_package_version ?? "unknown",
    env: process.env.NODE_ENV ?? "development",
  },
  timestamp: () => `,"@timestamp":"${new Date().toISOString()}"`,
  formatters: {
    bindings: () => ({}),
    level: (label) => ({ level: label.toUpperCase() }),
  },
  ...(LOG_FORMAT === "pretty" && {
    transport: {
      target: "pino-pretty",
      options: { colorize: true, translateTime: "SYS:standard" },
    },
  }),
});

const GITHUB_APP_ID = String(process.env.GITHUB_APP_ID);
const GITHUB_PRIVATE_KEY_PATH = process.env.GITHUB_PRIVATE_KEY_PATH!;
const GITHUB_WEBHOOK_SECRET = String(process.env.GITHUB_WEBHOOK_SECRET);
const DEPLOY_TARGET_URL =
  process.env.DEPLOY_TARGET_URL || "http://localhost:8080/internal/apps/deploy";
const PORT = Number(process.env.PORT) || 3001;

let GITHUB_PRIVATE_KEY: string;
try {
  GITHUB_PRIVATE_KEY = fs.readFileSync(GITHUB_PRIVATE_KEY_PATH, "utf8");
  logger.info(
    { keyPath: GITHUB_PRIVATE_KEY_PATH },
    "Loaded GitHub private key",
  );
} catch (err) {
  logger.fatal(
    { err, keyPath: GITHUB_PRIVATE_KEY_PATH },
    "Failed to read GitHub private key — exiting",
  );
  process.exit(1);
}

const MyOctokit = Octokit.plugin(paginateRest);
const githubApp = new App({
  appId: GITHUB_APP_ID,
  privateKey: GITHUB_PRIVATE_KEY,
  Octokit: MyOctokit,
});

const normalizeRepoUrl = (cloneUrl: string): string =>
  cloneUrl.replace(/\.git$/, "").replace(/\/$/, "");

const webhooks = new Webhooks({ secret: GITHUB_WEBHOOK_SECRET });

webhooks.on("push", async (event) => {
  const { repository, ref, after, installation, head_commit } = event.payload;

  if (!ref || !repository) {
    logger.warn("Received payload without 'ref' or 'repository'. Skipping.");
    return;
  }

  const branch = ref.replace("refs/heads/", "");
  const commitSha = after;
  const cloneUrl = repository.clone_url;
  const installationId = installation?.id;
  const repoUrl = normalizeRepoUrl(cloneUrl);

  const log = logger.child({
    event: "push",
    repo: repository.full_name,
    branch,
    commitSha,
    installationId,
  });

  log.info("Processing push webhook");

  const deployRequest = {
    repoUrl,
    branch,
    commitSha,
    ...(head_commit && {
      commitMessage: head_commit.message,
      authorName: head_commit.author.name,
      authorAvatarUrl:
        head_commit.author.username &&
        `https://github.com/${head_commit.author.username}.png`,
    }),
  };

  try {
    log.debug(
      { deployTarget: DEPLOY_TARGET_URL, payload: deployRequest },
      "Posting to deploy endpoint",
    );

    const response = await fetch(DEPLOY_TARGET_URL, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        [CORRELATION_ID_HEADER]: randomUUID(),
      },
      body: JSON.stringify(deployRequest),
    });

    const responseText = await response.text();

    if (!response.ok) {
      log.error(
        {
          statusCode: response.status,
          body: responseText,
          deployTarget: DEPLOY_TARGET_URL,
        },
        "Deploy endpoint returned non-2xx response",
      );
    } else {
      log.info(
        { statusCode: response.status, body: responseText },
        "Deploy request accepted",
      );
    }
  } catch (err) {
    log.error(
      { err, deployTarget: DEPLOY_TARGET_URL },
      "Failed to reach deploy endpoint",
    );
  }
});

webhooks.onError((error) => {
  logger.error({ err: error }, "Unhandled webhook error");
});

const app = express();
app.use(express.json());

/** Attach a per-request logger with a unique request ID. */
app.use((req: Request, res: Response, next: NextFunction) => {
  const correlationId =
    (req.headers[CORRELATION_ID_HEADER] as string) ??
    (req.headers[REQUEST_ID_HEADER] as string) ??
    randomUUID();
  (req as any).log = logger.child({
    correlationId,
    method: req.method,
    path: req.path,
    ip: req.ip,
  });
  res.setHeader(CORRELATION_ID_HEADER, correlationId);
  res.setHeader(REQUEST_ID_HEADER, correlationId);
  next();
});

/** Log every completed request with timing. */
app.use((req: Request, res: Response, next: NextFunction) => {
  const start = Date.now();
  res.on("finish", () => {
    const log: pino.Logger = (req as any).log ?? logger;
    const level =
      res.statusCode >= 500 ? "error" : res.statusCode >= 400 ? "warn" : "info";
    log[level](
      { statusCode: res.statusCode, durationMs: Date.now() - start },
      "Request completed",
    );
  });
  next();
});

app.get("/health", (_req: Request, res: Response) => {
  res.json({ status: "ok", service: SERVICE_NAME });
});

app.post("/webhook/github", async (req: Request, res: Response) => {
  const log: pino.Logger = (req as any).log;
  const deliveryId = req.headers["x-github-delivery"] as string;
  const signature = req.headers["x-hub-signature-256"] as string;

  log.debug({ deliveryId }, "GitHub webhook received");

  try {
    await webhooks.verify(JSON.stringify(req.body), signature);
    log.info({ deliveryId }, "Webhook signature verified");

    await webhooks.receive({
      id: deliveryId,
      name: "push",
      payload: req.body,
    });

    res.json({ success: true, message: "Webhook received and processed" });
  } catch (err) {
    log.warn({ err, deliveryId }, "Webhook verification failed");
    res.status(401).json({ error: "Webhook verification failed" });
  }
});

app.post("/internal/github/verify", async (req: Request, res: Response) => {
  const log: pino.Logger = (req as any).log;
  const { repoUrl, branch = "main" } = req.body;

  if (!repoUrl) {
    log.warn("Missing repoUrl in verify request");
    return res.status(400).json({ error: "repoUrl is required" });
  }

  const repoMatch = repoUrl.match(/github\.com\/([^\/]+)\/([^\/\.]+)/);
  if (!repoMatch) {
    log.warn({ repoUrl }, "Invalid GitHub repository URL");
    return res
      .status(400)
      .json({ error: "Invalid GitHub repository URL", success: false });
  }

  const [, owner, repo] = repoMatch;
  const repoFullName = `${owner}/${repo}`;
  log.info({ repoFullName, branch }, "Verifying repository access");

  try {
    const { data: installation } = await githubApp.octokit.request(
      "GET /repos/{owner}/{repo}/installation",
      { owner, repo },
    );

    log.info(
      { installationId: installation.id, repoFullName },
      "Found installation with repo access",
    );

    const installationOctokit = await githubApp.getInstallationOctokit(
      installation.id,
    );

    const { data: branchData } = await installationOctokit.request(
      "GET /repos/{owner}/{repo}/branches/{branch}",
      { owner, repo, branch },
    );

    const commitSha = branchData.commit.sha;

    const verifyResponse = {
      success: true,
      commitSha,
      commitMessage: branchData.commit.commit.message,
      ...(branchData.commit.author && {
        authorName: branchData.commit.commit.author?.name,
        authorAvatarUrl: branchData.commit.author.avatar_url,
      }),
    };
    log.info(
      { repoFullName, branch, commitSha },
      "Repository verified successfully",
    );

    return res.json({ ...verifyResponse, success: true });
  } catch (err: any) {
    if (err.status === 404) {
      log.warn(
        { repoFullName },
        "No installation found with access to repository",
      );
      return res.status(403).json({
        error:
          "GitHub App is not installed on this repository or repository does not exist",
        success: false,
      });
    }

    log.error(
      { err, repoFullName, branch },
      "Unexpected error during repository verification",
    );
    return res.status(500).json({
      error: "Failed to verify repository access",
      success: false,
    });
  }
});

app.get(
  "/internal/github/repositories",
  async (req: Request, res: Response) => {
    const log: pino.Logger = (req as any).log;
    const { installationId } = req.query;

    if (!installationId) {
      log.warn("Missing installationId in get repositories request");
      return res
        .status(400)
        .json({ error: "installationId query parameter is required" });
    }

    log.info({ installationId }, "Fetching repositories for installationId");

    log.info({ installationId, parsed: Number(installationId) }, "Parsed installationId");

    try {

      const installationOctokit = await githubApp.getInstallationOctokit(
        Number(installationId),
      );

      const repos = await installationOctokit.paginate(
        "GET /installation/repositories",
        { per_page: 100 },
        (repsonse) =>
          repsonse.data
            .filter(repo => !repo.private)
            .map(repo => ({
              repoUrl: normalizeRepoUrl(repo.clone_url),
              branch: repo.default_branch,
              pushedAt: repo.pushed_at,
            })),
      );

      repos.sort(
        (a, b) =>
          new Date(b.pushedAt || "").getTime() -
          new Date(a.pushedAt || "").getTime(),
      );

      log.info(
        { installationId, repoCount: repos.length },
        "Repositories fetched successfully",
      );
      return res.json({ success: true, repositories: repos });
    } catch (err: any) {
      log.error({ err, status: err.status, message: err.message }, "Error fetching repositories");
      // 401 happens if a user uninstalled their GitHub app (and old installationId is still in db)
      // so it should be handled as 403 to show GitHub installation prompt to UI / CRUD service
      if (err.status == 401 || err.status === 404) {
        log.warn({ installationId }, "No installation found for installationId");
        return res.status(403).json({
          error: "GitHub App is not installed for this user or organization",
          success: false,
        });
      }

      log.error({ err, installationId }, "Unexpected error fetching repositories");
      return res.status(500).json({
        error: "Failed to fetch repositories",
        success: false,
      });
    }
  },
);

app.get("/internal/github/user", async (req: Request, res: Response) => {
  const log: pino.Logger = (req as any).log;
  const { installationId } = req.query;

  if (!installationId) {
    log.warn("Missing installationId in user request");
    return res
      .status(400)
      .json({ error: "installationId query parameter is required" });
  }

  log.info({ installationId }, "Fetching user data for installation");

  try {
    const { data: installation } = await githubApp.octokit.request(
      "GET /app/installations/{installation_id}",
      { installation_id: Number(installationId) },
    );

    if (!installation.account) {
      log.warn({ installationId }, "Installation has no associated account");
      return res
        .status(404)
        .json({ error: "Installation account not found", success: false });
    }

    const { account } = installation;

    const user =
      "login" in account
        ? {
            name: account.login,
            avatarUrl: account.avatar_url,
            type: account.type,
          }
        : {
            // "user" is an org
            name: account.slug,
            avatarUrl: account.avatar_url,
            type: "Organization",
          };

    log.info(
      { installationId, login: user.name },
      "User data fetched successfully",
    );
    return res.json({ success: true, user });
  } catch (err: any) {
    if (err.status === 404) {
      log.warn({ installationId }, "Installation not found");
      return res
        .status(404)
        .json({ error: "Installation not found", success: false });
    }

    log.error({ err, installationId }, "Unexpected error fetching user data");
    return res
      .status(500)
      .json({ error: "Failed to fetch user data", success: false });
  }
});

app.use((err: Error, req: Request, res: Response, _next: NextFunction) => {
  const log: pino.Logger = (req as any).log ?? logger;
  log.error({ err }, "Unhandled application error");
  res.status(500).json({ error: "Internal server error" });
});

app.listen(PORT, "0.0.0.0", () => {
  logger.info(
    { port: PORT, deployTarget: DEPLOY_TARGET_URL },
    "GitHub Apps Webhook Service started",
  );
});

for (const signal of ["SIGINT", "SIGTERM"] as const) {
  process.on(signal, () => {
    logger.info({ signal }, "Shutting down gracefully");
    process.exit(0);
  });
}

process.on("unhandledRejection", (reason) => {
  logger.error({ reason }, "Unhandled promise rejection");
});

process.on("uncaughtException", (err) => {
  logger.fatal({ err }, "Uncaught exception — exiting");
  process.exit(1);
});
