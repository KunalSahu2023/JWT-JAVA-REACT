import { Link } from 'react-router-dom'

export default function UnauthorizedPage() {
    return (
        <div className="card">
            <h1>403 · Not allowed</h1>
            <p>You are logged in, but your role cannot open this page.</p>
            <Link to="/dashboard">Back to dashboard</Link>
        </div>
    )
}