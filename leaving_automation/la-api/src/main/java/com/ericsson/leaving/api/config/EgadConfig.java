package com.ericsson.leaving.api.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.core.support.LdapContextSource;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class EgadConfig {
    @Value("${ldap.url}")
    private String url;
    @Value("${ldap.port}")
    private String port;
    @Value("${ldap.username}")
    private String username;
    @Value("${ldap.pwd}")
    private String password;

    private static final String EGAD_CONNECTION_READ_TIMEOUT = "10000";

    @Bean
    public LdapTemplate ldapTemplate(LdapContextSource ldapContextSource) {
        return new LdapTemplate(ldapContextSource);
    }

    @Bean
    public LdapContextSource ldapContextSource() {
        LdapContextSource contextSource = new LdapContextSource();
        contextSource.setUrl(url + ":" + port);
        contextSource.setUserDn(username);
        contextSource.setPassword(password);
        contextSource.setPooled(false);
        contextSource.setReferral("follow");
        contextSource.setCacheEnvironmentProperties(false);
        contextSource.afterPropertiesSet();
        Map<String, Object> env = new HashMap<>();
        env.put("com.sun.jndi.ldap.connect.timeout", EGAD_CONNECTION_READ_TIMEOUT);
        contextSource.setBaseEnvironmentProperties(env);
        return contextSource;
    }
}
