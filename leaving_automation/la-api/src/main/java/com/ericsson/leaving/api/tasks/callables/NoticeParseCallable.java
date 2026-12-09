package com.ericsson.leaving.api.tasks.callables;

import com.ericsson.leaving.api.models.RequestCreateBean;
import com.ericsson.leaving.api.models.jpa.RequestInfo;
import com.ericsson.leaving.api.services.RequestService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.graph.models.Message;
import org.apache.commons.lang3.StringUtils;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Date;
import java.sql.Timestamp;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;

public class NoticeParseCallable implements Callable<Boolean> {
    private final Logger logger = LoggerFactory.getLogger(NoticeParseCallable.class);
    private final Message msg;
    private final RequestService requestService;

    public NoticeParseCallable(Message msg, RequestService requestService) {
        this.msg = msg;
        this.requestService = requestService;
    }

    @Override
    public Boolean call() throws Exception {
        Document doc = Jsoup.parse(msg.body.content);
        List<String> cells = Collections.emptyList();
        boolean headerFound = false;
        int index = 1;
        while(true) {
            // loop through all table rows
            String xpath = String.format("//tr[%d]/td", index++);
            Elements allCells = doc.selectXpath(xpath);
            cells = allCells.eachText();
            if (allCells.isEmpty() || headerFound) {
                break;
            }
            // if the row has at least 8 cells, and contains column name 'contract type',
            // mark the 'headerFound' as true
            if (cells.size() >= 8 && cells.stream().anyMatch("contract type"::equalsIgnoreCase)) {
                headerFound = true;
            }
        }

        if (cells.size() < 8) {
            logger.error("Not enough columns found from the email. Expected: 8, found " + cells.size());
            // also send notification error email if the content parsing fails
            this.requestService.sendNotificationError(msg.body.content,
                    new RuntimeException("Unable to parse the notice email content!"));
            return false;
        }

        ObjectMapper mapper = new ObjectMapper();
        RequestCreateBean bean = new RequestCreateBean();
        Timestamp startTime = Timestamp.from(Calendar.getInstance().toInstant());
        try {
            parseMessage(cells, bean);
            logger.info("[NoticeBot] Creating request: " + mapper.writeValueAsString(bean));
            RequestInfo request = this.requestService.createRequest("NoticeBot", bean, false);
            if (request.getCreatedTime().after(startTime)) {
                // only send emails for newly created requests
                this.requestService.sendNotificationEmail(request);
            }
            return true;
        } catch (ParseException | RuntimeException re) {
            this.requestService.sendNotificationError(mapper.writeValueAsString(bean), re);
        }
        return false;
    }

    private void parseMessage(List<String> cells, RequestCreateBean bean) throws ParseException {
        bean.setContractType(cells.get(0));
        bean.setEmployeeNumber(cells.get(1));
        bean.setName(cells.get(2));
        bean.setCropId(cells.get(3));
        bean.setLegalEntity(cells.get(4));
        bean.setCity(cells.get(5));
        if (msg.receivedDateTime != null) {
            bean.setNoticeDate(Timestamp.valueOf(msg.receivedDateTime.toLocalDateTime()));
        } else {
            bean.setNoticeDate(new Timestamp(System.currentTimeMillis()));
        }
        try {
            bean.setLastWorkingDate(Date.valueOf(cells.get(6)));
        } catch (IllegalArgumentException e) {
            throw new ParseException("Invalid formatted last working date: " + cells.get(6), 0);
        }
        bean.setLeavingReason(cells.get(7));

        if (StringUtils.isEmpty(bean.getContractType()) || StringUtils.isEmpty(bean.getCropId()) ||
                StringUtils.isEmpty(bean.getLegalEntity()) || StringUtils.isEmpty(bean.getLeavingReason()) ||
                bean.getLastWorkingDate() == null) {
            throw new ParseException("Missing one or multiple required fields: Crop ID, Legal Entity, Contract Type, " +
                    "Leaving Reason, and Last Working Date.", 0);
        }
    }
}
