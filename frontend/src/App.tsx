import { FormEvent, useEffect, useState } from "react";

interface AuthSession {
    token: string;
    userId: number;
    companyId: number;
    companyCode: string;
    fullName: string;
    email: string;
}

interface ClaimItem {
    claimId: number;
    companyId: number;
    branchId: number;
    claimNumber: string | null;
    policyNumber: string;
    vehicleRegNo: string;
    currentStage: string;
}

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || "").replace(/\/$/, "");
const STORAGE_KEY = "claimflow_auth_session";

export default function App() {
    const [session, setSession] = useState<AuthSession | null>(() => {
        const raw = localStorage.getItem(STORAGE_KEY);
        return raw ? (JSON.parse(raw) as AuthSession) : null;
    });

    const [companyCode, setCompanyCode] = useState("");
    const [email, setEmail] = useState("");
    const [authLoading, setAuthLoading] = useState(false);
    const [authError, setAuthError] = useState<string | null>(null);

    const [claims, setClaims] = useState<ClaimItem[]>([]);
    const [claimsLoading, setClaimsLoading] = useState(false);
    const [claimsError, setClaimsError] = useState<string | null>(null);

    useEffect(() => {
        if (!session) return;

        let cancelled = false;
        setClaimsLoading(true);
        setClaimsError(null);

        fetch(`${API_BASE_URL}/api/claims`, {
            headers: {
                Authorization: `Bearer ${session.token}`,
            },
        })
            .then(async (res) => {
                if (!res.ok) {
                    throw new Error(`Failed to load claims (${res.status})`);
                }
                return (await res.json()) as ClaimItem[];
            })
            .then((data) => {
                if (!cancelled) {
                    setClaims(data);
                }
            })
            .catch((err: Error) => {
                if (!cancelled) {
                    setClaimsError(err.message);
                }
            })
            .finally(() => {
                if (!cancelled) {
                    setClaimsLoading(false);
                }
            });

        return () => {
            cancelled = true;
        };
    }, [session]);

    async function handleLogin(e: FormEvent) {
        e.preventDefault();
        setAuthLoading(true);
        setAuthError(null);

        try {
            const res = await fetch(`${API_BASE_URL}/api/auth/login`, {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify({
                    companyCode: companyCode.trim(),
                    email: email.trim(),
                }),
            });

            if (!res.ok) {
                const msg = await res.text();
                throw new Error(msg || `Login failed (${res.status})`);
            }

            const data = (await res.json()) as AuthSession;
            localStorage.setItem(STORAGE_KEY, JSON.stringify(data));
            setSession(data);
        } catch (err) {
            setAuthError(err instanceof Error ? err.message : "Unable to log in");
        } finally {
            setAuthLoading(false);
        }
    }

    function handleLogout() {
        localStorage.removeItem(STORAGE_KEY);
        setSession(null);
        setClaims([]);
    }

    if (!session) {
        return (
            <main style={{ maxWidth: 420, margin: "4rem auto", padding: "1.5rem" }}>
                <h1>ClaimFlow Login</h1>
                <p>Sign in with your company code and work email.</p>

                <form onSubmit={handleLogin} style={{ display: "grid", gap: "0.75rem" }}>
                    <label>
                        Company Code
                        <input
                            type="text"
                            value={companyCode}
                            onChange={(e) => setCompanyCode(e.target.value)}
                            placeholder="e.g. ORG001"
                            required
                            style={{ width: "100%", padding: "0.5rem", marginTop: "0.25rem" }}
                        />
                    </label>

                    <label>
                        Email
                        <input
                            type="email"
                            value={email}
                            onChange={(e) => setEmail(e.target.value)}
                            placeholder="name@company.com"
                            required
                            style={{ width: "100%", padding: "0.5rem", marginTop: "0.25rem" }}
                        />
                    </label>

                    {authError && <p style={{ color: "crimson", margin: 0 }}>{authError}</p>}

                    <button type="submit" disabled={authLoading} style={{ padding: "0.6rem" }}>
                        {authLoading ? "Signing in..." : "Sign In"}
                    </button>
                </form>
            </main>
        );
    }

    return (
        <main style={{ maxWidth: 860, margin: "2.5rem auto", padding: "1.5rem" }}>
            <header style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
                <div>
                    <h1 style={{ margin: 0 }}>Claims</h1>
                    <p style={{ margin: "0.25rem 0 0" }}>
                        Company: <strong>{session.companyCode}</strong> (ID: {session.companyId}) · {session.fullName}
                    </p>
                </div>
                <button onClick={handleLogout}>Log Out</button>
            </header>

            <section style={{ marginTop: "1.5rem" }}>
                {claimsLoading && <p>Loading claims...</p>}
                {claimsError && <p style={{ color: "crimson" }}>{claimsError}</p>}

                {!claimsLoading && !claimsError && claims.length === 0 && (
                    <div style={{ padding: "2rem", border: "1px solid #ddd", borderRadius: 8 }}>
                        <strong>No claims found</strong>
                        <p style={{ margin: "0.4rem 0 0" }}>
                            There are currently no claims recorded for {session.companyCode}.
                        </p>
                    </div>
                )}

                {!claimsLoading && !claimsError && claims.length > 0 && (
                    <table width="100%" cellPadding={8} style={{ borderCollapse: "collapse" }}>
                        <thead>
                        <tr>
                            <th align="left">Claim ID</th>
                            <th align="left">Claim #</th>
                            <th align="left">Policy #</th>
                            <th align="left">Vehicle</th>
                            <th align="left">Stage</th>
                        </tr>
                        </thead>
                        <tbody>
                        {claims.map((c) => (
                            <tr key={c.claimId}>
                                <td>{c.claimId}</td>
                                <td>{c.claimNumber ?? "-"}</td>
                                <td>{c.policyNumber}</td>
                                <td>{c.vehicleRegNo}</td>
                                <td>{c.currentStage}</td>
                            </tr>
                        ))}
                        </tbody>
                    </table>
                )}
            </section>
        </main>
    );
}