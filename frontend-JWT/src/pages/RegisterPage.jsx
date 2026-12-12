import {useAuth} from "../context/useAuth.js";
import {Link, useNavigate} from "react-router-dom";
import {useState} from "react";
import {getErrorMessage, getFieldErrors} from "../api/errorMessage.js";

export default function RegisterPage(){
    const {register} = useAuth()
    const navigate = useNavigate()
    const[form, setForm] = useState({ name: '', email: '', password:'' })
    const[error, setError] = useState('')
    const[fieldErrors, setFieldErrors] = useState({})
    const[submitting, setSubmitting] = useState(false)

    function handleChange(e){
        setForm({...form, [e.target.name]: e.target.value })
    }

    async function handleSubmit(e){
        e.preventDefault()
        setError('')
        setFieldErrors({})
        setSubmitting(true)

        try {
            await register(form.name, form.email, form.password)
            navigate('/login', {state: {registered: true}}) //show "Account Created" on the login page.
        }catch(err){
            setError(getErrorMessage(err, 'Registration failed'))
            setFieldErrors(getFieldErrors(err))
        } finally {
            setSubmitting(false)
        }
    }

    return (
        <div className="card">
            <h1>Create account</h1>
            {error && <p className="error">{error}</p>}

            {/* noValidate: skip the browser's own checks so you can SEE your backend's @Valid messages */}
            <form onSubmit={handleSubmit} noValidate>
                <label>
                    Name
                    <input name="name" value={form.name} onChange={handleChange} />
                    {fieldErrors.name && <small className="error">{fieldErrors.name}</small>}
                </label>
                <label>
                    Email
                    <input name="email" type="email" value={form.email} onChange={handleChange} />
                    {fieldErrors.email && <small className="error">{fieldErrors.email}</small>}
                </label>
                <label>
                    Password (8-64 characters)
                    <input name="password" type="password" value={form.password} onChange={handleChange} />
                    {fieldErrors.password && <small className="error">{fieldErrors.password}</small>}
                </label>
                <button type="submit" disabled={submitting}>{submitting ? 'Creating...' : 'Register'}</button>
            </form>

            <p className="muted">Already registered? <Link to="/login">Login</Link></p>
        </div>
    )
}