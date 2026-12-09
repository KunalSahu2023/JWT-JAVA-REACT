package com.secure.backend_JWT.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import org.springframework.http.HttpHeaders;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

   public static final String JWT_ERROR_ATTRIBUTE = "jwt_error";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;

    public JwtAuthenticationFilter(JwtService jwtService, UserDetailsService userDetailsService) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {

        // No Bearer "header"? Nothing to do, continue the chain
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if(header == null || !header.startsWith(BEARER_PREFIX)){
            filterChain.doFilter(request, response);
            return;
        }

        //Cut off bearer to get the new raw token
        String token = header.substring(BEARER_PREFIX.length());
        try{

            // Verify signature + expiry, read the email from "sub"
            Claims claims = jwtService.parseClaims(token);
            String email = claims.getSubject();

            // Not Authorized yet in this request? Load the user and store them
            if(email !=null && SecurityContextHolder.getContext().getAuthentication() == null){
                UserDetails userDetails = userDetailsService.loadUserByUsername(email);
                var authentication= new UsernamePasswordAuthenticationToken(
                        userDetails, null, userDetails.getAuthorities());
                        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                        SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        }
        catch (ExpiredJwtException ex){
            request.setAttribute(JWT_ERROR_ATTRIBUTE, "Access token expired");
        } catch (JwtException | IllegalArgumentException | UsernameNotFoundException ex){
            request.setAttribute(JWT_ERROR_ATTRIBUTE, "Invalid access token");
        }

        // Always Continue the chain (invalid or valid)
        filterChain.doFilter(request, response);
    }
}
