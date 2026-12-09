package com.ericsson.leaving.api.security;

import com.auth0.jwk.Jwk;
import com.auth0.jwk.JwkException;
import com.auth0.jwk.JwkProvider;
import com.auth0.jwk.UrlJwkProvider;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.SignatureVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.ericsson.leaving.api.config.BotAccounts;
import com.ericsson.leaving.api.models.jpa.EmployeePI;
import com.ericsson.leaving.api.services.MemberService;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedCaseInsensitiveMap;

import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.security.interfaces.RSAPublicKey;
import java.util.*;
import java.util.regex.Pattern;

@Component
public class JwtFilter implements Filter {
    @Value("${sso.keys.url}")
    private String keysUrl;

    @Autowired
    private MemberService memberService;

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        MutableRequestWrapper httpRequest = new MutableRequestWrapper((HttpServletRequest) request);
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        String auth = httpRequest.getHeader("Authorization");
        String cropId = httpRequest.getHeader("cropId");
        if (auth == null || !auth.toLowerCase(Locale.ENGLISH).startsWith("bearer ") ||
                cropId == null || cropId.equalsIgnoreCase("null")) {
            // auth was not found in headers, return 401
            httpResponse.setStatus(HttpStatus.UNAUTHORIZED.value());
        } else {
            String token = auth.substring(7);
            DecodedJWT jwt = JWT.decode(token);
            if (jwt.getExpiresAt().before(Calendar.getInstance().getTime())) {
                // token has expired, return 401
                httpResponse.setStatus(HttpStatus.UNAUTHORIZED.value());
            } else {
                try {
                    JwkProvider provider = new UrlJwkProvider(new URL(keysUrl));
                    Jwk jwk = provider.get(jwt.getKeyId());
                    Algorithm algorithm = Algorithm.RSA256((RSAPublicKey) jwk.getPublicKey(), null);
                    algorithm.verify(jwt);
                    // sign in to Activiti
                    signInActiviti(cropId);
                    // move on
                    chain.doFilter(httpRequest, response);
                } catch (SignatureVerificationException | MalformedURLException | JwkException e) {
                    // signature verification failed, return 401
                    httpResponse.setStatus(HttpStatus.UNAUTHORIZED.value());
                }
            }
        }
    }

    public void signInActiviti(String cropId) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_ACTIVITI_USER"));
        if (!BotAccounts.isBot(cropId)) {
            EmployeePI employee = memberService.getEmployeeInfo(cropId);
            authorities.add(new SimpleGrantedAuthority("ROLE_ACTIVITI_ADMIN"));
            if (employee.getUsers() != null && !employee.getUsers().isEmpty()) {
                employee.getUsers().forEach(tu -> {
                    authorities.add(new SimpleGrantedAuthority("GROUP_" + tu.getTeam().getTeamName().toUpperCase()));
                });
            }
            if (employee.getRetireUsers() != null && !employee.getRetireUsers().isEmpty()) {
                employee.getRetireUsers().forEach(tu -> {
                    authorities.add(new SimpleGrantedAuthority("GROUP_RETIRE_" + tu.getTeam().getTeamName().toUpperCase()));
                });
            }
        }

        UserDetails user = new User(cropId, "", authorities);
        SecurityContextHolder.setContext(new SecurityContextImpl(new Authentication() {
            @Override
            public Collection<? extends GrantedAuthority> getAuthorities() {
                return user.getAuthorities();
            }

            @Override
            public Object getCredentials() {
                return user.getPassword();
            }

            @Override
            public Object getDetails() {
                return user;
            }

            @Override
            public Object getPrincipal() {
                return user;
            }

            @Override
            public boolean isAuthenticated() {
                return true;
            }

            @Override
            public void setAuthenticated(boolean isAuthenticated) throws IllegalArgumentException {
                // this is meant for bypassing security check for Activiti, nothing needs to be set
            }

            @Override
            public String getName() {
                return user.getUsername();
            }
        }));
        org.activiti.engine.impl.identity.Authentication.setAuthenticatedUserId(cropId);
    }

    static final class MutableRequestWrapper extends HttpServletRequestWrapper {
        // holds custom header and value mapping
        private final Map<String, String> customHeaders;

        public MutableRequestWrapper(HttpServletRequest request) {
            super(request);
            this.customHeaders = new LinkedCaseInsensitiveMap<>();
        }

        public void putHeader(String name, String value) {
            if (name == null) {
                return;
            }
            this.customHeaders.put(name, value);
        }

        public String getHeader(String name) {
            if (this.customHeaders.containsKey(name)) {
                return customHeaders.get(name);
            }
            // return from into the original wrapped object
            return ((HttpServletRequest) getRequest()).getHeader(name);
        }

        public Enumeration<String> getHeaderNames() {
            // create a set of the custom header names
            Set<String> set = new HashSet<>(customHeaders.keySet());
            Enumeration<String> e = ((HttpServletRequest) getRequest()).getHeaderNames();
            while (e.hasMoreElements()) {
                // add the names of the request headers into the list
                String n = e. nextElement();
                set.add(n);
            }

            // create en enumeration from the set and return
            return Collections.enumeration(set);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            // create a set of the custom header names
            Set<String> set = new HashSet<>();
            Optional.ofNullable(customHeaders.get(name)).ifPresent(set::add);
            Enumeration<String> e = ((HttpServletRequest) getRequest()).getHeaders(name);
            while (e.hasMoreElements()) {
                // add the names of the request headers into the list
                String n = e. nextElement();
                set.add(n);
            }

            // create en enumeration from the set and return
            return Collections.enumeration(set);
        }
    }
}
