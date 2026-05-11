import "dotenv/config";
import express from "express";
import { App } from "@octokit/app";
import { Webhooks } from "@octokit/webhooks";
import fs from "fs";

const GITHUB_APP_ID = String(process.env.GITHUB_APP_ID);
const GITHUB_PRIVATE_KEY = fs.readFileSync(
  process.env.GITHUB_PRIVATE_KEY_PATH!,
  "utf8",
);
const GITHUB_WEBHOOK_SECRET = String(process.env.GITHUB_WEBHOOK_SECRET);
const DEPLOY_TARGET_URL =
  process.env.DEPLOY_TARGET_URL || "http://localhost:8080/internal/apps/deploy";

const app = express();
app.use(express.json());

// Initialize GitHub App for API access
const githubApp = new App({
  appId: GITHUB_APP_ID,
  privateKey: GITHUB_PRIVATE_KEY,
});

// Initialize webhooks for signature verification
const webhooks = new Webhooks({
  secret: GITHUB_WEBHOOK_SECRET,
});

// Webhook handlers
webhooks.on("push", async (event) => {
  console.log("Received GitHub push webhook");

  const { repository, ref, after, installation } = event.payload;
  const branch = ref.replace("refs/heads/", "");
  const cloneUrl = repository.clone_url;
  const commitSha = after;
  const installationId = installation?.id;

  console.log("Webhook details:", {
    installationId,
    cloneUrl,
    branch,
    commitSha,
  });

  // Create deploy request
  const deployRequest = {
    repoUrl: cloneUrl,
    branch,
    commitSha,
  };

  console.log("Posting to deploy:", DEPLOY_TARGET_URL);
  console.log("Payload:", JSON.stringify(deployRequest, null, 2));

  try {
    const response = await fetch(DEPLOY_TARGET_URL, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
      },
      body: JSON.stringify(deployRequest),
    });

    const responseText = await response.text();
    console.log(`Deploy responded: ${response.status}`);
    console.log("Response:", responseText);
  } catch (error) {
    console.error("Failed to post to deploy:", error);
  }
});

// Health check endpoint
app.get("/health", (_, res) => {
  res.json({ status: "ok", service: "github-apps-webhook" });
});

// Webhook endpoint - receives GitHub push events
app.post("/webhook/github", async (req, res) => {
  console.log("=== GitHub Webhook Received ===");

  const signature = req.headers["x-hub-signature-256"] as string;
  const payload = req.body;

  try {
    await webhooks.verify(JSON.stringify(payload), signature);
    console.log("Webhook signature verified");

    // Emit the push event which triggers our handler
    await webhooks.receive({
      id: req.headers["x-github-delivery"] as string,
      name: "push",
      payload,
    });

    res.json({ success: true, message: "Webhook received and processed" });
  } catch (error) {
    console.error("Webhook verification failed:", error);
    res.status(401).json({ error: "Webhook verification failed" });
  }
});

app.post("/internal/github/verify", async (req, res) => {
  console.log("Verifying GitHub repository access");

  const { repoUrl, branch = "main" } = req.body;

  if (!repoUrl) {
    return res.status(400).json({ error: "repoUrl is required" });
  }

  try {
    // Extract owner/repo from URL
    const repoMatch = repoUrl.match(/github\.com\/([^\/]+)\/([^\/\.]+)/);
    if (!repoMatch) {
      return res
        .status(400)
        .json({ error: "Invalid GitHub repository URL", success: false });
    }

    const [, owner, repo] = repoMatch;
    console.log(`Checking access to: ${owner}/${repo} on branch: ${branch}`);

    // Get all installations for this app
    const { data: installations } = await githubApp.octokit.request(
      "GET /app/installations",
    );

    console.log(`Found ${installations.length} installations`);

    // Find installation that has access to this repo
    let targetInstallation = null;
    for (const installation of installations) {
      try {
        const octokit = await githubApp.getInstallationOctokit(installation.id);

        const { data: repoData } = await octokit.request(
          "GET /repos/{owner}/{repo}",
          {
            owner,
            repo,
          },
        );

        console.log(
          `Installation ${installation.id} has access to ${owner}/${repo}`,
        );
        targetInstallation = installation;
        break;
      } catch (error) {
        // This installation doesn't have access, continue checking others
        console.log(`Installation ${installation.id} does not have access`);
        continue;
      }
    }

    if (!targetInstallation) {
      return res.status(403).json({
        error:
          "No GitHub App installation found with access to this repository",
        success: false,
      });
    }

    // Get the latest commit SHA for the specified branch
    const octokit = await githubApp.getInstallationOctokit(
      targetInstallation.id,
    );
    const { data: branchData } = await octokit.request(
      "GET /repos/{owner}/{repo}/branches/{branch}",
      {
        owner,
        repo,
        branch,
      },
    );

    const commitSha = branchData.commit.sha;
    console.log(`Latest commit SHA for ${branch}: ${commitSha}`);

    res.json({
      commitSha,
      success: true,
    });
  } catch (error) {
    console.error("Repository verification failed:", error);
    res.status(500).json({
      error: "Failed to verify repository access",
      success: false,
    });
  }
});

const PORT = Number(process.env.PORT) || 3001;

app.listen(PORT, "0.0.0.0", () => {
  console.log(`
╔════════════════════════════════════════════════════════════╗
║        GitHub Apps Webhook Service Started                 ║
╚════════════════════════════════════════════════════════════╝

deploy target: ${DEPLOY_TARGET_URL}

Waiting for GitHub webhooks...
  `);
});
