// temp-listener.js - Temporary test listener
const express = require("express");
const app = express();
app.use(express.json());

const PORT = 8080;
app.post("/internal/apps/deploy", (req, res) => {
  console.log("\n" + "=".repeat(60));
  console.log("DEPLOY LISTENER RECEIVED REQUEST");
  console.log("=".repeat(60));
  console.log("Payload:", JSON.stringify(req.body, null, 2));
  console.log("=".repeat(60) + "\n");

  // Send success response
  res.json({
    status: "received",
    message: "Deploy request received by listener",
    receivedAt: new Date().toISOString(),
  });
});

app.get("/health", (req, res) => {
  res.json({ status: "listening" });
});

app.listen(PORT, () => {
  console.log(`\nTemporary deploy listener running on port ${PORT}`);
  console.log(
    `📍 Endpoint: POST http://localhost:${PORT}/internal/apps/deploy\n`,
  );
});
