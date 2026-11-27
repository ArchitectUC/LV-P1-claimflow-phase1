import { useEffect, useState } from 'react'
import './App.css'

type Health = { status: string; service: string; javaVersion: string }

function App() {
  const [health, setHealth] = useState<Health | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    fetch('/api/health')
      .then((res) => {
        if (!res.ok) throw new Error(`HTTP ${res.status}`)
        return res.json() as Promise<Health>
      })
      .then(setHealth)
      .catch((e: Error) => setError(e.message))
  }, [])

  return (
    <main className="app">
      <h1>ClaimFlow</h1>
      <p>Motor claims assessment for Sahyadri General Insurance Company Limited</p>
      <section className="card">
        <h2>Backend status</h2>
        {health && (
          <p>
            {health.service}: <strong>{health.status}</strong> (Java {health.javaVersion})
          </p>
        )}
        {error && <p className="error">Backend unreachable: {error}</p>}
        {!health && !error && <p>Checking…</p>}
      </section>
    </main>
  )
}

export default App
