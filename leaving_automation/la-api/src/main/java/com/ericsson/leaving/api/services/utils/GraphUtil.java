package com.ericsson.leaving.api.services.utils;

import com.azure.core.credential.TokenRequestContext;
import com.azure.identity.ClientSecretCredential;
import com.azure.identity.ClientSecretCredentialBuilder;
import com.microsoft.graph.authentication.TokenCredentialAuthProvider;
import com.microsoft.graph.http.GraphServiceException;
import com.microsoft.graph.models.BodyType;
import com.microsoft.graph.models.EmailAddress;
import com.microsoft.graph.models.ItemBody;
import com.microsoft.graph.models.Message;
import com.microsoft.graph.models.Recipient;
import com.microsoft.graph.models.User;
import com.microsoft.graph.models.UserSendMailParameterSet;
import com.microsoft.graph.requests.*;
import jakarta.annotation.PostConstruct;
import okhttp3.Request;
import org.apache.commons.lang3.StringUtils;

import org.apache.logging.log4j.util.Strings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.lang.reflect.Field;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

@Component
public class GraphUtil {
    private final Logger logger = LoggerFactory.getLogger(GraphUtil.class);
    private ClientSecretCredential credential;
    private GraphServiceClient<Request> graphClient;

    @Value("${sso.keys.cid}")
    private String clientId;
    @Value("${sso.keys.tid}")
    private String tenantId;
    @Value("${sso.keys.csr}")
    private String clientSecret;
    @Value("${sso.keys.signum}")
    private String signumFieldName;
    @Value("${spring.activiti.mailServerDefaultFrom}")
    private String mailFromOid;
    @Value("${spring.activiti.mailEnabled}")
    private Boolean mailEnabled;

    private static final String USER_SELECT =
            "id,employeeId,displayName,country,city,mail,companyName,department";
    @PostConstruct
    public void initialize() {
        initClient();
    }

    private void initClient() {
        this.credential = new ClientSecretCredentialBuilder()
                .clientId(clientId)
                .tenantId(tenantId)
                .clientSecret(clientSecret)
                .build();
        try {
            final TokenCredentialAuthProvider authProvider = new TokenCredentialAuthProvider(
                    List.of("https://graph.microsoft.com/.default"), this.credential);
            this.graphClient = GraphServiceClient.builder()
                    .authenticationProvider(authProvider)
                    .buildClient();
        } catch (Exception e) {
            logger.error("Failed to initialize graph client!", e);
        }
    }

    private void refreshAppOnlyToken() throws RuntimeException {
        if (this.credential == null) {
            throw new RuntimeException("Graph credential is not initialized!");
        }
        String[] graphScopes = new String[] { "https://graph.microsoft.com/.default" };
        TokenRequestContext context = new TokenRequestContext();
        context.addScopes(graphScopes);

        try {
            this.credential.getToken(context).block();
        } catch (Exception e) {
            logger.error("Failed to get AppOnly token!", e);
        }
    }

    public List<Message> getNoticeEmails(String noticeUserId, Timestamp lastSync) throws RuntimeException {
        if (this.graphClient == null) {
            throw new RuntimeException("Graph client is not initialized!");
        }

        refreshAppOnlyToken();
        List<Message> emails = new ArrayList<>();
        try {
            MessageCollectionRequest request = this.graphClient.users(noticeUserId).messages().buildRequest();
            if (lastSync != null) {
                Instant instant = Instant.ofEpochMilli(lastSync.getTime());
                instant = instant.plusSeconds(1);
                LocalDateTime ldt = instant.atZone(ZoneOffset.UTC).toLocalDateTime();
                String receiveDate = DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(ldt);
                request = request.filter(String.format("(ReceivedDateTime ge %sZ)", receiveDate));
                logger.info("Reading notice emails since {}", receiveDate);
            } else {
                logger.info("Reading notice emails from scratch.");
            }
            while (true) {
                MessageCollectionPage page = request.get();
                if (page == null || page.getCurrentPage().isEmpty()) {
                    break;
                }
                emails.addAll(page.getCurrentPage());
                MessageCollectionRequestBuilder nextBuilder = page.getNextPage();
                if (nextBuilder != null) {
                    request = nextBuilder.buildRequest();
                } else {
                    break;
                }
            }
        } catch (Exception e) {
            logger.error("Failed to read notice emails!", e);
            throw new RuntimeException("Failed to read notice emails!", e);
        }
        return emails;
    }

    public void sendOutboundEmail(List<String> toList, List<String> ccList, String mailSubject, String htmlBody) {
        if (this.graphClient == null) {
            throw new RuntimeException("Graph client is not initialized!");
        }
        if (toList == null || toList.isEmpty()) {
            throw new RuntimeException("At least one recipient is required");
        }
        if (!mailEnabled) {
            logger.debug("Mail sending is disabled, please use the log entries below for debugging...");
            logger.debug("To: {}", Strings.join(toList, ','));
            logger.debug("Cc: {}", ccList == null ? "null" : Strings.join(ccList, ','));
            logger.debug("Subject: {}", mailSubject);
            logger.debug("Body:");
            logger.debug(htmlBody);
            return;
        }

        refreshAppOnlyToken();
        try {
            Message message = new Message();
            message.subject = mailSubject;

            ItemBody body = new ItemBody();
            body.contentType = BodyType.HTML;
            body.content = htmlBody;
            message.body = body;

            message.toRecipients = toRecipients(toList);
            if (ccList != null && !ccList.isEmpty()) {
                message.ccRecipients = toRecipients(ccList);
            }

            UserSendMailParameterSet params = UserSendMailParameterSet.newBuilder()
                .withMessage(message)
                .withSaveToSentItems(false)
                .build();
            graphClient.users(mailFromOid)
                .sendMail(params)
                .buildRequest()
                .post();

            logger.info("Graph accepted mail '{}' for {} recipient(s)", mailSubject, toList.size());
        } catch (GraphServiceException e) {
            int status = e.getResponseCode();
            String message = String.format("Graph sendMail failed (status=%d)", status);
            if (status == 429) {
                logger.warn("Graph throttled sending '{}'. Retry with backoff.", mailSubject);
                message = String.format("Graph throttled sending '%s'. Retry with backoff.", mailSubject);
            } else if (status == 403) {
                logger.error("403 sending as {}. Check Mail.Send admin consent, that the mailbox "
                          + "exists, and any Exchange application access policy.", mailFromOid, e);
                message = String.format("403 sending as '%s'. Check Mail.Send admin consent, that the mailbox exists, and any Exchange application access policy.", mailFromOid);
            } else if (status == 404) {
                logger.error("Sender mailbox {} not found.", mailFromOid, e);
                message = String.format("Sender mailbox '%s' not found.", mailFromOid);
            }
            throw new RuntimeException(message, e);
        } catch (Exception e) {
            logger.error("Failed to send emails via Graph API!", e);
            throw new RuntimeException("Failed to send emails!", e);
        }
    }

    /**
     * Retryable: no HTTP status (network/timeout), 408, 429 and 5xx.
     * Other 4xx (400 bad recipient, 401/403 consent, 404 missing mailbox, 413 oversized body)
     * are permanent and must not burn the delivery budget.
     */
    public static boolean isRetryable(Throwable e) {
        Integer status = getResponseStatus(e);
        return status == null || status == 408 || status == 429 || status >= 500;
    }

    /** HTTP status of the Graph failure, or null when the cause chain carries none. */
    public static Integer getResponseStatus(Throwable e) {
        // sendOutboundEmail wraps GraphServiceException in a RuntimeException, so walk the cause chain.
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof GraphServiceException gse) {
                return gse.getResponseCode();
            }
        }
        return null;
    }

    private LinkedList<Recipient> toRecipients(List<String> addresses) {
        LinkedList<Recipient> list = new LinkedList<>();
        for (String address : addresses) {
            EmailAddress ea = new EmailAddress();
            ea.address = address;
            Recipient r = new Recipient();
            r.emailAddress = ea;
            list.add(r);
        }
        return list;
    }

    public List<String> getMemberships(String userOid) {
        if (this.graphClient == null) {
            throw new RuntimeException("Graph client is not initialized!");
        }

        refreshAppOnlyToken();
        List<String> memberships = new ArrayList<>();
        try {
            GroupCollectionRequest request = this.graphClient.users(userOid).memberOfAsGroup().buildRequest();
            while (true) {
                GroupCollectionPage page = request.get();
                if (page == null || page.getCurrentPage().isEmpty()) {
                    break;
                }
                memberships.addAll(page.getCurrentPage().stream().map(group -> group.id).toList());
                GroupCollectionRequestBuilder nextBuilder = page.getNextPage();
                if (nextBuilder != null) {
                    request = nextBuilder.buildRequest();
                } else {
                    break;
                }
            }
        } catch (Exception e) {
            logger.error("Failed to read memberships of current user!", e);
        }
        return memberships;
    }

    public boolean hasDirectReports(String userOid) {
        if (this.graphClient == null) {
            throw new RuntimeException("Graph client is not initialized!");
        }

        refreshAppOnlyToken();
        try {
            UserCollectionRequest request2 = this.graphClient.users(userOid).directReportsAsUser().buildRequest();
            UserCollectionPage members = request2.get();
            if (members!= null && !members.getCurrentPage().isEmpty()) {
                return true;
            }
        } catch (Exception e) {
            logger.error("Failed to read direct reports of current user!", e);
        }
        return false;
    }

    public List<String> getGroupUsers(String groupId) {
        if (this.graphClient == null) {
            throw new RuntimeException("Graph client is not initialized!");
        }

        refreshAppOnlyToken();
        List<String> users = new ArrayList<>();
        try {
            UserCollectionRequest request = this.graphClient.groups(groupId).membersAsUser().buildRequest().select(signumFieldName);
            Field signumField = User.class.getDeclaredField(signumFieldName);
            while (true) {
                UserCollectionPage page = request.get();
                if (page == null || page.getCurrentPage().isEmpty()) {
                    break;
                }
                page.getCurrentPage().forEach(au -> {
                    try {
                        users.add((String) signumField.get(au));
                    } catch (IllegalAccessException ignore) {}
                });
                UserCollectionRequestBuilder nextBuilder = page.getNextPage();
                if (nextBuilder != null) {
                    request = nextBuilder.buildRequest();
                } else {
                    break;
                }
            }
        } catch (Exception e) {
            logger.error("Failed to read group users!", e);
        }
        return users;
    }

    public User findUserByCropId(String cropId) {
        if (this.graphClient == null) {
            throw new RuntimeException("Graph client is not initialized!");
        }
        if (StringUtils.isEmpty(cropId)) {
            return null;
        }

        refreshAppOnlyToken();
        try {
            // OData string literals escape a single quote by doubling it.
            String escaped = cropId.replace("'", "''");
            // The Graph property holding the cropId is deployment specific, see sso.keys.signum.
            String filter = signumFieldName + " eq '" + escaped + "' "
                    + "and accountEnabled eq true "
                    + "and userType eq 'Member'";

            UserCollectionRequest request = this.graphClient.users().buildRequest()
                    .filter(filter)
                    .select(USER_SELECT)
                    .top(10)      // detect duplicates, don't blind-limit to 1
                    .count(true); // required for advanced query
            // Filtering on this property is an advanced query and needs eventual consistency.
            request.addHeader("ConsistencyLevel", "eventual");

            UserCollectionPage page = request.get();
            List<User> users = page == null ? null : page.getCurrentPage();
            if (users == null || users.isEmpty()) {
                return null;
            }
            if (users.size() > 1) {
                logger.warn("Graph: multiple members matched {} {}, using the first one.", signumFieldName, cropId);
            }
            return users.get(0);
        } catch (Exception e) {
            logger.error("Graph: failed to fetch user by " + signumFieldName + " " + cropId, e);
            return null;
        }
    }

    public String findManagerCropId(User user) {
        if (this.graphClient == null) {
            throw new RuntimeException("Graph client is not initialized!");
        }
        if (user == null || StringUtils.isEmpty(user.id)) {
            return null;
        }

        refreshAppOnlyToken();
        try {
            // 1) Resolve the manager's object id. With $expand=manager the manager comes back as a
            //    DirectoryObject whose typed "id" is reliably returned (nested $select/additionalData is not).
            User expanded = this.graphClient.users(user.id).buildRequest()
                    .expand("manager")
                    .get();
            if (expanded == null || expanded.manager == null || StringUtils.isEmpty(expanded.manager.id)) {
                return null;
            }
            // 2) Fetch the manager as a User and read the property holding the cropId, see sso.keys.signum.
            User managerUser = this.graphClient.users(expanded.manager.id).buildRequest()
                    .select(signumFieldName)
                    .get();
            if (managerUser == null) {
                return null;
            }
            return (String) User.class.getDeclaredField(signumFieldName).get(managerUser);
        } catch (Exception e) {
            logger.error("Graph: failed to fetch manager of user " + user.id, e);
            return null;
        }
    }
}
