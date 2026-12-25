import express from "express";
import fs from "fs";
import path from "path";
import { fileURLToPath } from "url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const app = express();
const PORT = 5000;
const DATA_DIR = path.join(__dirname, "data");
const DB_FILE = path.join(DATA_DIR, "items.json");

let launchCount = 0;

app.use(express.json());

function ensureDb() {
  if (!fs.existsSync(DATA_DIR)) fs.mkdirSync(DATA_DIR, { recursive: true });
  if (!fs.existsSync(DB_FILE)) {
    const seed = [
      { id: 1, title: "Edit src/App.jsx (React Frontend)", tag: "React", done: false },
      { id: 2, title: "Edit server.js (Express REST API)", tag: "Express", done: true },
    ];
    fs.writeFileSync(DB_FILE, JSON.stringify(seed, null, 2));
  }
}

const readItems = () => {
  ensureDb();
  return JSON.parse(fs.readFileSync(DB_FILE, "utf8"));
};

const writeItems = (items) => {
  ensureDb();
  fs.writeFileSync(DB_FILE, JSON.stringify(items, null, 2));
};

app.get("/api/health", (req, res) => {
  res.json({
    ok: true,
    stack: "React 18 + Vite + Express",
    runtime: "Node.js " + process.version,
    launches: launchCount,
    uptimeSec: Math.floor(process.uptime()),
  });
});

app.post("/api/launch", (req, res) => {
  launchCount++;
  res.json({ ok: true, launches: launchCount, message: `Express API Verified (#${launchCount})` });
});

app.get("/api/items", (req, res) => {
  res.json(readItems());
});

app.post("/api/items", (req, res) => {
  const { title, tag } = req.body || {};
  if (!title || !title.trim()) return res.status(400).json({ error: "Title required" });
  const items = readItems();
  const created = { id: Date.now(), title: title.trim(), tag: tag || "React", done: false };
  items.unshift(created);
  writeItems(items);
  res.status(201).json(created);
});

app.patch("/api/items/:id", (req, res) => {
  const id = Number(req.params.id);
  const items = readItems();
  const item = items.find((i) => i.id === id);
  if (!item) return res.status(404).json({ error: "Not found" });
  item.done = !item.done;
  writeItems(items);
  res.json(item);
});

app.delete("/api/items/:id", (req, res) => {
  const id = Number(req.params.id);
  writeItems(readItems().filter((i) => i.id !== id));
  res.json({ deleted: id });
});

ensureDb();
app.listen(PORT, "127.0.0.1", () => {
  console.log(`Express API running on http://127.0.0.1:${PORT}`);
});
