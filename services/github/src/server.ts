import "dotenv/config";
import { Hono } from "hono";
import { serve } from "@hono/node-server";
import { App } from "@octokit/app";
import { Octokit } from "@octokit/core";
import { Webhooks } from "@octokit/webhooks";
import { paginateRest } from "@octokit/plugin-paginate-rest";
import { randomUUID } from "crypto";
import fs from "fs";
import pino from "pino";

type Variables = {
  log: pino.Logger;
  correlationId: string;
};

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

const app = new Hono<{ Variables: Variables }>();

/** Attach a per-request logger with a unique request ID. */
app.use(async (c, next) => {
  const correlationId =
    c.req.header(CORRELATION_ID_HEADER) ??
    c.req.header(REQUEST_ID_HEADER) ??
    randomUUID();

  const reqLogger = logger.child({
    correlationId,
    method: c.req.method,
    path: c.req.path,
    ip: c.req.header("x-forwarded-for") ?? "unknown",
  });

  c.set("log", reqLogger);
  c.set("correlationId", correlationId);

  c.res.headers.set(CORRELATION_ID_HEADER, correlationId);
  c.res.headers.set(REQUEST_ID_HEADER, correlationId);

  await next();
});

/** Log every completed request with timing. */
app.use(async (c, next) => {
  const start = Date.now();
  await next();
  const log = c.get("log") ?? logger;
  const status = c.res.status;
  const level = status >= 500 ? "error" : status >= 400 ? "warn" : "info";
  log[level](
    { statusCode: status, durationMs: Date.now() - start },
    "Request completed",
  );
});

app.get("/health", (c) => {
  return c.json({ status: "ok", service: SERVICE_NAME });
});

app.post("/webhook/github", async (c) => {
  const log = c.get("log");
  const deliveryId = c.req.header("x-github-delivery");
  const signature = c.req.header("x-hub-signature-256");

  log.debug({ deliveryId }, "GitHub webhook received");

  try {
    const body = await c.req.json();

    await webhooks.verify(JSON.stringify(body), signature!);
    log.info({ deliveryId }, "Webhook signature verified");

    await webhooks.receive({
      id: deliveryId!,
      name: "push",
      payload: body,
    });

    return c.json({ success: true, message: "Webhook received and processed" });
  } catch (err) {
    log.warn({ err, deliveryId }, "Webhook verification failed");
    return c.json({ error: "Webhook verification failed" }, 401);
  }
});

app.post("/internal/github/verify", async (c) => {
  const log = c.get("log");
  const body = await c.req.json();
  const { repoUrl, branch = "main" } = body;

  if (!repoUrl) {
    log.warn("Missing repoUrl in verify request");
    return c.json({ error: "repoUrl is required" }, 400);
  }

  const repoMatch = repoUrl.match(/github\.com\/([^\/]+)\/([^\/\.]+)/);
  if (!repoMatch) {
    log.warn({ repoUrl }, "Invalid GitHub repository URL");
    return c.json(
      { error: "Invalid GitHub repository URL", success: false },
      400,
    );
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

    return c.json({ ...verifyResponse, success: true });
  } catch (err: any) {
    if (err.status === 404) {
      log.warn(
        { repoFullName },
        "No installation found with access to repository",
      );
      return c.json(
        {
          error:
            "GitHub App is not installed on this repository or repository does not exist",
          success: false,
        },
        403,
      );
    }

    log.error(
      { err, repoFullName, branch },
      "Unexpected error during repository verification",
    );
    return c.json(
      {
        error: "Failed to verify repository access",
        success: false,
      },
      500,
    );
  }
});

app.get("/internal/github/repositories", async (c) => {
  const log = c.get("log");
  const installationId = c.req.query("installationId");

  if (!installationId) {
    log.warn("Missing installationId in get repositories request");
    return c.json({ error: "installationId query parameter is required" }, 400);
  }

  log.info({ installationId }, "Fetching repositories for installationId");

  log.info(
    { installationId, parsed: Number(installationId) },
    "Parsed installationId",
  );

  try {
    const installationOctokit = await githubApp.getInstallationOctokit(
      Number(installationId),
    );

    const repos = await installationOctokit.paginate(
      "GET /installation/repositories",
      { per_page: 100 },
      (repsonse) =>
        repsonse.data.map((repo) => ({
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
    return c.json({ success: true, repositories: repos });
  } catch (err: any) {
    log.error(
      { err, status: err.status, message: err.message },
      "Error fetching repositories",
    );
    // 401 happens if a user uninstalled their GitHub app (and old installationId is still in db)
    // so it should be handled as 403 to show GitHub installation prompt to UI / CRUD service
    if (err.status == 401 || err.status === 404) {
      log.warn({ installationId }, "No installation found for installationId");
      return c.json(
        {
          error: "GitHub App is not installed for this user or organization",
          success: false,
        },
        403,
      );
    }

    log.error(
      { err, installationId },
      "Unexpected error fetching repositories",
    );
    return c.json(
      {
        error: "Failed to fetch repositories",
        success: false,
      },
      500,
    );
  }
});

app.get("/internal/github/user", async (c) => {
  const log = c.get("log");
  const installationId = c.req.query("installationId");

  if (!installationId) {
    log.warn("Missing installationId in user request");
    return c.json({ error: "installationId query parameter is required" }, 400);
  }

  log.info({ installationId }, "Fetching user data for installation");

  try {
    const { data: installation } = await githubApp.octokit.request(
      "GET /app/installations/{installation_id}",
      { installation_id: Number(installationId) },
    );

    if (!installation.account) {
      log.warn({ installationId }, "Installation has no associated account");
      return c.json(
        { error: "Installation account not found", success: false },
        404,
      );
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
    return c.json({ success: true, user });
  } catch (err: any) {
    if (err.status === 404) {
      log.warn({ installationId }, "Installation not found");
      return c.json({ error: "Installation not found", success: false }, 404);
    }

    log.error({ err, installationId }, "Unexpected error fetching user data");
    return c.json({ error: "Failed to fetch user data", success: false }, 500);
  }
});

app.post("/internal/github/token", async (c) => {
  const log = c.get("log");
  const body = await c.req.json();
  const { repoUrl } = body;

  if (!repoUrl) {
    log.warn("Missing repoUrl in token request");
    return c.json({ error: "repoUrl is required" }, 400);
  }

  // Extract owner and repo from the URL
  const repoMatch = repoUrl.match(/github\.com\/([^\/]+)\/([^\/\.]+)/);
  if (!repoMatch) {
    log.warn({ repoUrl }, "Invalid GitHub repository URL");
    return c.json(
      { error: "Invalid GitHub repository URL", success: false },
      400,
    );
  }

  const [, owner, repo] = repoMatch;
  const repoFullName = `${owner}/${repo}`;
  log.info({ repoFullName }, "Generating scoped installation token");

  try {
    const { data: installation } = await githubApp.octokit.request(
      "GET /repos/{owner}/{repo}/installation",
      { owner, repo },
    );

    const { data: tokenData } = await githubApp.octokit.request(
      "POST /app/installations/{installation_id}/access_tokens",
      {
        installation_id: installation.id,
        repositories: [repo],
      },
    );

    log.info(
      { installationId: installation.id, repoFullName },
      "Successfully generated scoped installation token",
    );

    return c.json({
      success: true,
      token: tokenData.token,
      expiresAt: tokenData.expires_at,
    });
  } catch (err: any) {
    if (err.status === 404) {
      log.warn(
        { repoFullName },
        "No installation found with access to repository",
      );
      return c.json(
        {
          error: "GitHub App is not installed on this repository",
          success: false,
        },
        403,
      );
    }

    log.error(
      { err, repoFullName },
      "Unexpected error generating installation token",
    );
    return c.json(
      {
        error: "Failed to generate installation token",
        success: false,
      },
      500,
    );
  }
});

app.onError((err, c) => {
  const log = c.get("log") ?? logger;
  log.error({ err }, "Unhandled application error");
  return c.json({ error: "Internal server error" }, 500);
});

serve({ fetch: app.fetch, port: PORT, hostname: "0.0.0.0" }, ({ port }) => {
  logger.info(
    { port, deployTarget: DEPLOY_TARGET_URL },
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
