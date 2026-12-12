import { useEffect, useState } from 'react'
import api from '../api/axios'
import { getErrorMessage } from '../api/errorMessage'
import { getAccessToken } from '../api/tokenStore'

// Decode the middle part of a JWT just to SHOW it. Never trust this for security decisions.
function decodeJwtPayload(token) {
    try {
        const base64 = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
        return JSON.parse(atob(base64))
    } catch {
        return null
    }
}

export default function DashboardPage() {
    const [profile, setProfile] = useState(null)
    const [error, setError] = useState('')
    const [loadedAt, setLoadedAt] = useState(null)

    function loadProfile() {
        return api
            .get('/users/me')
            .then((res) => {
                setProfile(res.data)
                setLoadedAt(new Date())
            })
            .catch((err) => setError(getErrorMessage(err)))
    }

    // Load once when the page opens
    useEffect(() => {
        loadProfile()
    }, [])

    function handleReload() {
        setError('')
        loadProfile()
    }

    const token = getAccessToken()
    const payload = token ? decodeJwtPayload(token) : null

    return (
        <div className="card wide">
            <h1>Dashboard</h1>
            {error && <p className="error">{error}</p>}
            {!profile && !error && <p className="muted">Loading your profile...</p>}

            {profile && (
                <table>
                    <tbody>
                    <tr><th>ID</th><td>{profile.id}</td></tr>
                    <tr><th>Name</th><td>{profile.name}</td></tr>
                    <tr><th>Email</th><td>{profile.email}</td></tr>
                    <tr><th>Role</th><td>{profile.role}</td></tr>
                    <tr><th>Joined</th><td>{new Date(profile.createdAt).toLocaleString()}</td></tr>
                    </tbody>
                </table>
            )}

            <button onClick={handleReload}>Call GET /api/users/me again</button>
            {loadedAt && <span className="muted"> last loaded {loadedAt.toLocaleTimeString()}</span>}

            {payload && (
                <>
                    <h2>Your access token (decoded payload)</h2>
                    <pre>{JSON.stringify(payload, null, 2)}</pre>
                    <p className="muted">
                        Issued {new Date(payload.iat * 1000).toLocaleTimeString()} · expires{' '}
                        {new Date(payload.exp * 1000).toLocaleTimeString()}
                    </p>
                </>
            )}
        </div>
    )
}