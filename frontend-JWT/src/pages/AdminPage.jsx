import { useEffect, useState } from 'react'
import api from '../api/axios'
import { getErrorMessage } from '../api/errorMessage'

export default function AdminPage() {
    const [users, setUsers] = useState([])
    const [error, setError] = useState('')
    const [loading, setLoading] = useState(true)

    useEffect(() => {
        api
            .get('/admin/users')
            .then((res) => setUsers(res.data))
            .catch((err) => setError(getErrorMessage(err)))
            .finally(() => setLoading(false))
    }, [])

    return (
        <div className="card wide">
            <h1>Admin · All users</h1>
            {error && <p className="error">{error}</p>}
            {loading && <p className="muted">Loading users...</p>}

            {!loading && !error && (
                <>
                    <p className="muted">{users.length} registered users</p>
                    <table>
                        <thead>
                        <tr><th>ID</th><th>Name</th><th>Email</th><th>Role</th><th>Joined</th></tr>
                        </thead>
                        <tbody>
                        {users.map((u) => (
                            <tr key={u.id}>
                                <td>{u.id}</td>
                                <td>{u.name}</td>
                                <td>{u.email}</td>
                                <td>{u.role}</td>
                                <td>{new Date(u.createdAt).toLocaleDateString()}</td>
                            </tr>
                        ))}
                        </tbody>
                    </table>
                </>
            )}
        </div>
    )
}