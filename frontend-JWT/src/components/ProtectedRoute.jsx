
import {Navigate, Outlet, useLocation} from "react-router-dom";
import {useAuth} from "../context/useAuth.js";

export default function ProtectedRoute({ roles }){
    const {user, loading} = useAuth();
    const location = useLocation();

    if(loading){
        return <p className="center">Checking your session...</p>
    }
    if(!user){
        // remember where the user wanted to go, so we can send them back after login
        return <Navigate to="/login" replace state={{from: location.pathname}} />
    }

    if(roles && !roles.includes(user.role)){
        return <Navigate to ="/unauthorized" replace />
    }
    return <Outlet />

}