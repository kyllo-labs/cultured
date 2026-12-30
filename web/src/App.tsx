import { useCallback, useEffect, useState } from "react";

type Task = {
  id: string;
  batch_id: string;
  kind: "recurring" | "exit";
  action: string;
  due_at: string;
  status: "pending" | "done" | "skipped";
  completed_at: string | null;
  note: string | null;
  overdue?: boolean;
};

type Batch = { id: string; name: string; type: string; status: string };
type Template = { key: string; name: string; type: string };

const TOKEN_KEY = "cultured.token";

async function api<T>(path: string, init?: RequestInit): Promise<T> {
  const token = localStorage.getItem(TOKEN_KEY) ?? "";
  const res = await fetch(`/api${path}`, {
    ...init,
    headers: {
      ...(init?.body ? { "Content-Type": "application/json" } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...init?.headers,
    },
  });
  if (!res.ok) throw new Error(`${res.status} ${await res.text()}`);
  return res.json() as Promise<T>;
}

function fmtDue(iso: string): string {
  const d = new Date(iso);
  return d.toLocaleDateString(undefined, { month: "short", day: "numeric" }) +
    " " + d.toLocaleTimeString(undefined, { hour: "2-digit", minute: "2-digit" });
}

export default function App() {
  const [tasks, setTasks] = useState<Task[]>([]);
  const [batches, setBatches] = useState<Batch[]>([]);
  const [templates, setTemplates] = useState<Template[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [showForm, setShowForm] = useState(false);
  const [name, setName] = useState("");
  const [template, setTemplate] = useState("");
  const [token, setToken] = useState(localStorage.getItem(TOKEN_KEY) ?? "");
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    localStorage.setItem(TOKEN_KEY, token);
  }, [token]);

  const refresh = useCallback(async () => {
    try {
      const [t, b, tpl] = await Promise.all([
        api<Task[]>("/tasks"),
        api<Batch[]>("/batches"),
        api<Template[]>("/templates"),
      ]);
      // overdue first, then by due time
      const order = (x: Task) => (x.overdue ? 0 : 1);
      setTasks([...t].sort((a, b) => order(a) - order(b) || a.due_at.localeCompare(b.due_at)));
      setBatches(b);
      setTemplates(tpl);
      setError(null);
    } catch (e) {
      setError(String(e));
    }
  }, []);

  useEffect(() => {
    refresh();
  }, [refresh]);

  async function act(id: string, verb: "complete" | "skip") {
    setBusy(true);
    try {
      await api(`/tasks/${id}/${verb}`, { method: "POST" });
      await refresh();
    } catch (e) {
      setError(String(e));
    } finally {
      setBusy(false);
    }
  }

  async function createBatch(e: React.FormEvent) {
    e.preventDefault();
    setBusy(true);
    try {
      await api("/batches", {
        method: "POST",
        body: JSON.stringify({ name, template }),
      });
      setName("");
      setShowForm(false);
      await refresh();
    } catch (e) {
      setError(String(e));
    } finally {
      setBusy(false);
    }
  }

  const batchName = (id: string) => batches.find((b) => b.id === id)?.name ?? "?";

  return (
    <main className="app">
      <header>
        <h1>Cultured</h1>
        <button onClick={() => setShowForm((s) => !s)} aria-label="new batch">
          +
        </button>
      </header>

      {showForm && (
        <form onSubmit={createBatch} className="new-batch">
          <input
            placeholder="Batch name"
            value={name}
            onChange={(e) => setName(e.target.value)}
            required
          />
          <select value={template} onChange={(e) => setTemplate(e.target.value)} required>
            <option value="" disabled>
              Template…
            </option>
            {templates.map((t) => (
              <option key={t.key} value={t.key}>
                {t.name}
              </option>
            ))}
          </select>
          <button disabled={busy}>Start</button>
        </form>
      )}

      {error && <p className="error">{error}</p>}

      <details className="settings">
        <summary>Settings</summary>
        <input
          type="password"
          placeholder="Access token"
          value={token}
          onChange={(e) => setToken(e.target.value)}
        />
      </details>

      {tasks.length === 0 ? (
        <p className="empty">Nothing due. 🎉</p>
      ) : (
        <ul className="tasks">
          {tasks.map((t) => (
            <li key={t.id} className={t.overdue ? "overdue" : ""}>
              <div className="row">
                <span className="action">{t.action}</span>
                <span className="due">{fmtDue(t.due_at)}</span>
              </div>
              <div className="row meta">
                <span className="batch">{batchName(t.batch_id)}</span>
                <span className="btns">
                  <button disabled={busy} onClick={() => act(t.id, "skip")} aria-label="skip">
                    ○
                  </button>
                  <button disabled={busy} onClick={() => act(t.id, "complete")} aria-label="done">
                    ✓
                  </button>
                </span>
              </div>
            </li>
          ))}
        </ul>
      )}
    </main>
  );
}
