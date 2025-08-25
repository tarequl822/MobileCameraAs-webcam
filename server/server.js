import express, { raw } from "express";
import cors from "cors";
import path from "path";
import { fileURLToPath } from "url";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const app = express();
app.use(cors());

let lastFrame = null;
let lastUpdated = 0;

// Receive raw JPEG frames from the phone
app.post("/upload", raw({ type: "image/jpeg", limit: "10mb" }), (req, res) => {
  //console.log(`[UPLOAD] Received frame - size: ${req.body.length} bytes`);
  if (req.body && req.body.length > 0) {
    lastFrame = req.body;
    lastUpdated = Date.now();
    res.sendStatus(200);
  console.log(`Frame received at ${new Date(lastUpdated).toISOString()}`);
  } else {
    res.sendStatus(400);
  }
});

// Serve MJPEG stream
app.get("/stream", (req, res) => {
  res.writeHead(200, {
    "Cache-Control": "no-cache, no-store, must-revalidate",
    "Pragma": "no-cache",
    "Connection": "close",
    "Content-Type": "multipart/x-mixed-replace; boundary=frame",
  });

  const interval = setInterval(() => {
    if (lastFrame) {
      res.write(`--frame\r\n`);
      res.write(`Content-Type: image/jpeg\r\n`);
      res.write(`Content-Length: ${lastFrame.length}\r\n\r\n`);
      res.write(lastFrame);
      res.write(`\r\n`);
    }
  }, 60);

  req.on("close", () => clearInterval(interval));
});

// Serve viewer.html
app.get("/", (req, res) => {
  res.sendFile(path.join(__dirname, "viewer.html"));
});

const PORT = process.env.PORT || 5000;
app.listen(PORT, () => {
  console.log(`✅ Server running at http://localhost:${PORT}`);
  console.log(`📹 Video stream: http://localhost:${PORT}/stream`);
  console.log(`⬆️ Upload endpoint: http://localhost:${PORT}/upload`);
});
