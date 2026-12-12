import { useState } from 'react'
import { Link, Navigate, useLocation } from 'react-router-dom'
import { getErrorMessage } from '../api/errorMessage'
import { useAuth } from '../context/useAuth'

export default function LoginPage() {
    const { login, isAuthenticated } = useAuth()
    const location = useLocation()
    const [email, setEmail] = useState('')
    const [password, setPassword] = useState('')
    const [error, setError] = useState('')
    const [submitting, setSubmitting] = useState(false)

    // ONE place decides where to go after login (see the Step 21 race-condition lesson)
    const from = location.state?.from || '/dashboard'
    if (isAuthenticated) {
        return <Navigate to={from} replace />
    }

    async function handleSubmit(e) {
        e.preventDefault() // stop the browser's default full-page form submit
        setError('')
        setSubmitting(true)
        try {
            await login(email, password) // on success: setUser -> re-render -> <Navigate> above
        } catch (err) {
            setError(getErrorMessage(err, 'Login failed'))
            setSubmitting(false)
        }
    }

    return (
        <div className="card">
            <h1>Login</h1>
            {location.state?.registered && <p className="success">Account created. Please log in.</p>}
            {location.state?.from && <p className="muted">Please log in to open {location.state.from}</p>}
            {error && <p className="error">{error}</p>}

            <form onSubmit={handleSubmit}>
                <label>
                    Email
                    <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
                </label>
                <label>
                    Password
                    <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required />
                </label>
                <button type="submit" disabled={submitting}>{submitting ? 'Logging in...' : 'Login'}</button>
            </form>

            <p className="muted">No account? <Link to="/register">Register</Link></p>
            <p className="hint">Demo: admin@secureauth.dev / Admin@123 · user@secureauth.dev / User@1234</p>
        </div>
    )
}