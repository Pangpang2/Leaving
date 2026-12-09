package com.ericsson.leaving.api.services.utils;

import com.ericsson.leaving.api.models.mvm.MvmResponse;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.util.Pair;
import org.springframework.stereotype.Component;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.net.URI;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Component
public class RESTUtil {
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${mvm.api.url}")
    private String mvmApiUrl;
    @Value("${mvm.api.username}")
    private String mvmUser;
    @Value("${mvm.api.pwd}")
    private String mvmPwd;

    public Pair<Integer, MvmResponse> getMvmResponse(String type, String cropId) throws Exception {
        ObjectNode payload = mapper.createObjectNode();
        payload.put("type", type);
        payload.put("input", cropId);

        try (CloseableHttpClient httpClient = getHttpClient()) {
            HttpPost post = new HttpPost(URI.create(mvmApiUrl));
            post.addHeader("Content-Type", "application/json");
            post.addHeader("USERID", mvmUser);
            post.addHeader("PSW", mvmPwd);
            post.setEntity(new StringEntity(mapper.writeValueAsString(payload)));

            CloseableHttpResponse response = httpClient.execute(post);
            int statusCode = response.getStatusLine().getStatusCode();
            if (statusCode == 200) {
                MvmResponse entity = mapper.readValue(response.getEntity().getContent().readAllBytes(),
                        new TypeReference<>() {
                        });
                return Pair.of(statusCode, entity);
            } else {
                return Pair.of(statusCode, new MvmResponse());
            }
        }
    }

    private CloseableHttpClient getHttpClient() throws Exception {
        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(null, trustAllCerts, null);

        return HttpClients.custom()
                .setSSLContext(sslContext)
                .build();
    }

    private final TrustManager[] trustAllCerts = new TrustManager[] {
            new X509TrustManager() {
                private final List<X509Certificate> certList = new ArrayList<>();

                @Override
                public void checkClientTrusted(X509Certificate[] x509Certificates, String s) throws CertificateException {
                    // no exception thrown as we're bypassing the cert check
                    Collections.addAll(certList, x509Certificates);
                }

                @Override
                public void checkServerTrusted(X509Certificate[] x509Certificates, String s) throws CertificateException {
                    // no exception thrown as we're bypassing the cert check
                    Collections.addAll(certList, x509Certificates);
                }

                @Override
                public X509Certificate[] getAcceptedIssuers() {
                    X509Certificate[] accepted = new X509Certificate[certList.size()];
                    accepted = certList.toArray(accepted);
                    return accepted;
                }
            }
    };
}
