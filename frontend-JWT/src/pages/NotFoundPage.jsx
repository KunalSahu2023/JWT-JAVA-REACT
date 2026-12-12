import { Link } from 'react-router-dom'

export default function NotFoundPage() {
    return (
        <div className="card">
            <h1>404 · Page not found</h1>
            <p className="muted">There is nothing at this address.</p>
            <Link to="/">Go home</Link>
        </div>
    )
}