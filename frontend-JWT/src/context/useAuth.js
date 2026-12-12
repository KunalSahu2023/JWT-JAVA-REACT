import {useContext} from "react";
import {AuthContext} from "./AuthContext.js";

export function useAuth(){
    const context = useContext(AuthContext);
    if (!context){
        throw new Error('used Auth must be saved inside <AuthProvider>');
    }
    return context;
}