import { useEffect, useState } from "react";

const THEMES = [
  { id: "aurora", label: "Theme: Aurora" },
  { id: "emerald", label: "Theme: Emerald" },
  { id: "sunset", label: "Theme: Sunset" },
];

export default function App() {
  const [themeIdx, setThemeIdx] = useState(0);
  const [activeTab, setActiveTab] = useState("speed");
  const [localTime, setLocalTime] = useState("");
  const [health, setHealth] = useState(null);
  const [statusText, setStatusText] = useState("Ready");

  useEffect(() => {
    const updateTime = () => {
      setLocalTime(
        new Date().toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })
      );
    };
    updateTime();
    const timer = setInterval(updateTime, 15000);
    return () => clearInterval(timer);
  }, []);

  async function fetchHealth() {
    try {
      const res = await fetch("/api/health");
      setHealth(await res.json());
    } catch {
      setHealth({ ok: false });
    }
  }

  useEffect(() => {
    fetchHealth();
  }, []);

  useEffect(() => {
    document.body.setAttribute("data-theme", THEMES[themeIdx].id);
  }, [themeIdx]);

  async function handleLaunch() {
    setStatusText("Running...");
    try {
      const res = await fetch("/api/launch", { method: "POST" });
      const data = await res.json();
      setStatusText(`Active (#${data.launches})`);
      fetchHealth();
    } catch {
      setStatusText("Ready");
    }
  }

  return (
    <div className="nova-page">
      <div className="nova-glow" />

      <main className="nova-shell">
        <header className="nova-nav">
          <div className="nova-brand">
            <span className="nova-dot" />
            <span>NovaStudio</span>
          </div>
          <button
            type="button"
            className="nova-theme-btn"
            onClick={() => setThemeIdx((i) => (i + 1) % THEMES.length)}
          >
            {THEMES[themeIdx].label}
          </button>
        </header>

        <section className="nova-hero">
          <p className="nova-kicker">Built Offline • localhost:3000</p>
          <h1>
            Build Fast.
            <br />
            <span className="nova-grad">Ship Beautiful.</span>
          </h1>
          <p className="nova-lead">
            A sleek multi-file React &amp; Express starter running natively inside CodeEditor IDE.
          </p>
        </section>

        <div className="nova-tabs" role="tablist">
          <button
            type="button"
            className={activeTab === "speed" ? "nova-tab active" : "nova-tab"}
            onClick={() => setActiveTab("speed")}
          >
            Speed
          </button>
          <button
            type="button"
            className={activeTab === "design" ? "nova-tab active" : "nova-tab"}
            onClick={() => setActiveTab("design")}
          >
            Design
          </button>
          <button
            type="button"
            className={activeTab === "devtools" ? "nova-tab active" : "nova-tab"}
            onClick={() => {
              setActiveTab("devtools");
              fetchHealth();
            }}
          >
            DevTools
          </button>
        </div>

        <section className="nova-card">
          {activeTab === "speed" && (
            <>
              <h2>0ms Cold Start</h2>
              <p className="nova-desc">
                Instant React, Vite &amp; Express execution with live backend API connectivity.
              </p>
              <div className="nova-divider" />
              <div className="nova-metrics">
                <div>
                  <div className="nova-val">60 FPS</div>
                  <div className="nova-lbl">Smooth UI</div>
                </div>
                <div>
                  <div className="nova-val">0 KB</div>
                  <div className="nova-lbl">Downloads</div>
                </div>
                <div>
                  <div className="nova-val">{localTime || "--:--"}</div>
                  <div className="nova-lbl">Local Time</div>
                </div>
              </div>
            </>
          )}

          {activeTab === "design" && (
            <>
              <h2>Aurora Glass UI</h2>
              <p className="nova-desc">
                Responsive dark surfaces, clean typography, and instant theme switching in React.
              </p>
              <div className="nova-divider" />
              <div className="nova-metrics">
                {THEMES.map((t, idx) => (
                  <button
                    key={t.id}
                    type="button"
                    className={themeIdx === idx ? "nova-chip active" : "nova-chip"}
                    onClick={() => setThemeIdx(idx)}
                  >
                    {t.label.replace("Theme: ", "")}
                  </button>
                ))}
              </div>
            </>
          )}

          {activeTab === "devtools" && (
            <>
              <h2>Express Backend Live</h2>
              <p className="nova-desc">
                Live response from <code>/api/health</code> via Express server:
              </p>
              <pre className="nova-json">
                {JSON.stringify(health || { status: "connecting" }, null, 2)}
              </pre>
            </>
          )}
        </section>

        <div className="nova-cta">
          <button type="button" className="nova-launch" onClick={handleLaunch}>
            Launch Action
          </button>
          <span className="nova-ready">{statusText}</span>
        </div>
      </main>
    </div>
  );
}
