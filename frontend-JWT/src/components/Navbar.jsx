import {useAuth} from "../context/useAuth.js";
import {Link, NavLink, useNavigate} from "react-router-dom";

export default function Navbar() {
    const {user, isAdmin, logout} = useAuth();
    const navigate = useNavigate();

    async function handleLogout() {
        await logout()
        navigate('/login')
    }

    return (
        <nav className="navbar">
            <Link to="/" className="brand">SecureAuth</Link>
            <div className="nav-links">
                {user ? (
                    <>
                        <NavLink to="/dashboard">Dashboard</NavLink>
                        {isAdmin && <NavLink to="/admin">Admin</NavLink>}
                        <span className="muted">{user.name} ({user.role})</span>
                        <button className="btn-secondary" onClick={handleLogout}>Logout</button>
                    </>
                ) : (
                    <>
                        <NavLink to="/login">Login</NavLink>
                        <NavLink to="/register">Register</NavLink>
                    </>
                )}
            </div>
        </nav>
    )
}

