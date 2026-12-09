package com.ericsson.leaving.api.services.utils;

import com.ericsson.leaving.api.models.jpa.EmployeePI;
import com.ericsson.leaving.api.models.jpa.RequestInfo;
import com.ericsson.leaving.api.models.jpa.RequestItem;
import com.ericsson.leaving.api.models.jpa.TeamInfo;
import com.ericsson.leaving.api.services.MemberService;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.Rectangle;
import com.lowagie.text.*;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.activiti.engine.HistoryService;
import org.activiti.engine.history.HistoricProcessInstance;
import org.activiti.engine.history.HistoricTaskInstance;
import org.activiti.engine.history.HistoricVariableInstance;
import org.activiti.engine.history.HistoricVariableInstanceQuery;
import org.apache.commons.lang3.StringUtils;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.*;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;

public class PDFGen {
    private final static Logger logger = LoggerFactory.getLogger(PDFGen.class);

    private final static List<Element> elements = new ArrayList<>();
    private final static List<Integer> pageBreaks = new ArrayList<>();
    private final static String newLine = "<br/>";
    private final static Float multiLine = 1.4F;
    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd");

    private static Font titleFont;
    private static Font normalFont;
    private static Font boldFont;
    private static Font italicFont;

    private static Properties wordings;

    public static void initFonts() throws IOException {
        String fontFile = System.getenv("CPLA_FONT_PATH");
        if (fontFile == null) {
            throw new FileNotFoundException();
        }
        BaseFont bfFong = BaseFont.createFont(fontFile, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
        titleFont = new Font(bfFong, 11.8F, Font.BOLD);
        normalFont = new Font(bfFong, 8F);
        boldFont = new Font(bfFong, 8F, Font.BOLD);
        italicFont = new Font(bfFong, 8F, Font.BOLDITALIC);
    }

    public static void initModuleWording() throws IOException {
        String wordingFile = System.getenv("CPLA_MODULE_WORDING");
        if (wordingFile == null) {
            throw new FileNotFoundException();
        }

        wordings = new Properties();
        wordings.load(new FileInputStream(wordingFile));
    }

    public static void addContent(MemberService service, HistoryService historyService, RequestInfo request,
                                  AESUtil aesUtil, String reminder1, String reminder2)
            throws Exception {
        // clear elements
        elements.clear();
        pageBreaks.clear();

        addTitle();
        addPersonalInfo(request, aesUtil);
        addReminder(reminder1);

        try {
            addModules(service, historyService, request);
        } catch (IOException ioe) {
            logger.error("Error parsing modules!", ioe);
        }
        addReminder(reminder2);
        addSignature();
        pageBreaks.add(elements.size());
    }

    private static void addModules(MemberService service, HistoryService historyService, RequestInfo request)
            throws IOException {

        List<RequestItem> itemList = request.getItemList();

        String curCategory = "";
        for (RequestItem item : itemList) {
            if (item.getModule().getProcessId().equalsIgnoreCase("PostSubmit")
                    || item.getModule().getProcessId().equalsIgnoreCase("WeComRemove")) {
                // do not include PostSubmit / WeComRemove into the checklist
                continue;
            }
            if (!item.getModule().getCategory().equalsIgnoreCase(curCategory)) {
                addModuleHeader(item.getModule().getCategory());
                addActionLab();
                curCategory = item.getModule().getCategory();
            }
            addModuleCells(service, historyService, request, item);
        }
    }

    private static void addModuleHeader(String content) {
        PdfPTable handoverTitleTable = new PdfPTable(1);
        addTableCell(content,handoverTitleTable,italicFont,Rectangle.BOX);
        elements.add(handoverTitleTable);
    }

    public static void addContent(String content) {
        String actual = content.replace(newLine, "\r\n");
        elements.add(new Paragraph(actual, normalFont));
        pageBreaks.add(elements.size());
    }

    public static ByteArrayOutputStream generate() throws IOException {
        ByteArrayOutputStream outStream = new ByteArrayOutputStream();
        try (Document doc2 = new Document()) {
            PdfWriter.getInstance(doc2, outStream);
            doc2.open();
            try{
                String logoImagePath = System.getenv("CPLA_LOGO_IMAGE_PATH");
                Image image = Image.getInstance(logoImagePath);
                float height = doc2.getPageSize().getHeight();
                image.setAbsolutePosition(88, height-55F); // 设置图片在PDF中的绝对位置
                image.scaleAbsolute(16F,16F);//设置图片大小
                doc2.add(image);
            }catch (Exception e){
                logger.error("could not find image");
            }
            for (int i=0; i<elements.size(); i++) {
                doc2.add(elements.get(i));
                if (pageBreaks.contains(i+1)) {
                    doc2.newPage();
                }
            }
        }
        return outStream;
    }

    private static void addTitle() throws IOException {
        Paragraph title = new Paragraph();
        title.add(new Chunk("Leaving Check List (离职记录表)\n",titleFont));
        title.add(new Chunk("\n",titleFont));
        title.setAlignment(Element.ALIGN_CENTER);
        elements.add(title);
    }

    private static void addPersonalInfo(RequestInfo request, AESUtil aesUtil)
            throws Exception {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");

        String salt = request.getEmployee().getSalt();

        PdfPTable piTable = new PdfPTable(4);
        piTable.setWidths(new int[] { 25, 35, 25, 35 });

        addTableCell("Name of Employee:", piTable, boldFont, Rectangle.NO_BORDER);
        addTableCell(request.getEmployee().getName(), piTable, normalFont, Rectangle.NO_BORDER);
        addTableCell("Employee No.:", piTable, boldFont, Rectangle.NO_BORDER);
        addTableCell(request.getEmployee().getEmployeeNumber(), piTable, normalFont, Rectangle.NO_BORDER);
        addTableCell("Legal Entity:", piTable, boldFont, Rectangle.NO_BORDER);
        addTableCell(request.getWorkflow().getLegalEntity().getContent(), piTable, normalFont, Rectangle.NO_BORDER);
        addTableCell("City:", piTable, boldFont, Rectangle.NO_BORDER);
        addTableCell(request.getEmployee().getCity(), piTable, normalFont, Rectangle.NO_BORDER);
        addTableCell("Line Manager:", piTable, boldFont, Rectangle.NO_BORDER);
        addTableCell(request.getEmployee().getLineManagerCropId(), piTable, normalFont, Rectangle.NO_BORDER);
        addTableCell("Last Working Day:", piTable, boldFont, Rectangle.NO_BORDER);
        addTableCell(sdf.format(request.getLastWorkingDate()), piTable, normalFont, Rectangle.NO_BORDER);
        addTableCell("Mobile Phone:", piTable, boldFont, Rectangle.NO_BORDER);
        String phone = request.getEmployee().getPhone();
        try {
            phone = aesUtil.decode(phone, salt);
        } catch (Exception ignore) {}
        addTableCell(phone, piTable, normalFont, Rectangle.NO_BORDER);
        addTableCell("Personal Email:", piTable, boldFont, Rectangle.NO_BORDER);
        String email = request.getEmployee().getEmail();
        try {
            email = aesUtil.decode(email, salt);
        } catch (Exception ignore) {}
        addTableCell(email, piTable, normalFont, Rectangle.NO_BORDER);
        // add a blank line
        addTableCell("", piTable, normalFont, Rectangle.NO_BORDER);
        addTableCell("", piTable, normalFont, Rectangle.NO_BORDER);
        addTableCell("", piTable, normalFont, Rectangle.NO_BORDER);
        addTableCell("", piTable, normalFont, Rectangle.NO_BORDER);

        elements.add(piTable);
    }

    private static void addReminder(String content) {
        PdfPTable table = new PdfPTable(1);
        String actual = content.replace(newLine, "\r\n");
        actual = Jsoup.clean(actual, Safelist.basic());
        actual = actual.replace("\n", "\r\n")
                .replace("<li>", "* ")
                .replace("&lt;!-- page break --&gt;", "\r\n")
                .replace("&amp;", "&");
        while (actual.contains("<")) {
            int start = actual.indexOf("<");
            int end = actual.indexOf(">", start);
            String tag = actual.substring(start, end+1);
            actual = actual.replace(tag, "");
        }
        actual += "\r\n";
        addTableCell(actual, table, normalFont, 15, Color.WHITE);
        elements.add(table);
    }

    private static void addActionLab() {
        PdfPTable pdfPTable = new PdfPTable(new float[]{ 55F,45F });
        addTableCell("Action", pdfPTable, boldFont,15,Color.LIGHT_GRAY);
        addTableCell("Status", pdfPTable, boldFont,15,Color.LIGHT_GRAY);
        elements.add(pdfPTable);

    }

    private static void addModuleCells(MemberService service, HistoryService historyService,
                                       RequestInfo request, RequestItem module) {
        PdfPTable taskTable = new PdfPTable(new float[]{ 55F,45F });

        // add module wordings
        PdfPCell moduleCell = new PdfPCell();
        moduleCell.setVerticalAlignment(moduleCell.ALIGN_MIDDLE);
        addModuleDesc(moduleCell, historyService, module);
        taskTable.addCell(moduleCell);

        // 添加status cell
        PdfPCell statusCell = new PdfPCell();
        statusCell.setVerticalAlignment(statusCell.ALIGN_MIDDLE);
        addStatuContent(statusCell, service, historyService, module,
                request.getEmployee().getCropId(), normalFont);
        taskTable.addCell(statusCell);

        taskTable.completeRow();

        elements.add(taskTable);
    }

    @SuppressWarnings("unchecked")
    private static void addModuleDesc(PdfPCell pdfPCell, HistoryService historyService, RequestItem requestItem) {
        Paragraph elements = new Paragraph();
        elements.setMultipliedLeading(multiLine);
        elements.add(new Chunk(requestItem.getModule().getName() + "\r\n", boldFont));

        HistoricVariableInstanceQuery varQuery = historyService.createHistoricVariableInstanceQuery()
                .processInstanceId(requestItem.getItemInstanceId());
        String processId = requestItem.getModule().getProcessId().toLowerCase(Locale.ENGLISH);
        String basicProp = processId + ".basic";
        switch (processId) {
            case "resignationletter":
            case "serviceinvention":
                break;
            case "handover":
                String handover = String.valueOf(wordings.get(basicProp));
                HistoricVariableInstance tasksVar = varQuery.variableName("tasks").singleResult();
                if (tasksVar!= null) {
                    List<Boolean> selections = (List<Boolean>) tasksVar.getValue();
                    for (int i = 0; i < selections.size(); i++) {
                        StringBuilder replace = new StringBuilder("items");
                        if (selections.get(i)) {
                            replace.insert(0, wordings.get(processId + ".item" + i) + "\r\n");
                        }
                        handover = handover.replace("items", replace);
                    }
                }
                handover = handover.replace("items", "");
                handover += "\r\n";
                elements.add(new Chunk(handover, normalFont));
                break;
            case "furniture":
                String furniture = String.valueOf(wordings.get(basicProp));
                HistoricVariableInstance ownedVar = varQuery.variableName("owned").singleResult();
                if (ownedVar!= null) {
                    if ((Boolean) ownedVar.getValue()) {
                        furniture += "\r\n" + wordings.get(processId + ".true");
                        furniture += "\r\n* Total value: " + varQuery.variableName("totalValue").singleResult().getValue();
                        furniture += "\r\n* Concur Claim Date: " + varQuery.variableName("claim").singleResult().getValue();
                        furniture += "\r\n* Owning month: " + varQuery.variableName("owningMonth").singleResult().getValue();
                        furniture += "\r\n* Ratio of Buy-out: " + varQuery.variableName("ratio").singleResult().getValue();
                        furniture += "\r\n* Refund: " + varQuery.variableName("cost").singleResult().getValue();
                    }
                }
                furniture += "\r\n\r\n";
                elements.add(new Chunk(furniture, normalFont));
                break;
            case "workinjury":
                String workInjury = getModuleDescription(varQuery, processId, basicProp, "injury");
                elements.add(new Chunk(workInjury, normalFont));
                break;
            case "pension":
                String pension = getModuleDescription(varQuery, processId, basicProp, "pensionNeeded");
                elements.add(new Chunk(pension, normalFont));
                break;
            case "residence":
                String residence = getModuleDescription(varQuery, processId, basicProp, "holding");
                elements.add(new Chunk(residence, normalFont));
                break;
            case "simonly":
                String simOnly = String.valueOf(wordings.get(basicProp));
                HistoricVariableInstance ownedSimOnly = varQuery.variableName("owned").singleResult();
                if (ownedSimOnly!= null) {
                    if ((Boolean) ownedSimOnly.getValue()) {
                        HistoricVariableInstance simOnlyStatus = varQuery.variableName("simOnlyStatus").singleResult();
                        if (simOnlyStatus != null) {
                            String status = (String) simOnlyStatus.getValue();
                            simOnly += "\r\n" + wordings.get(processId + "." + status);
                            if (status.equalsIgnoreCase("transfer")) {
                                HistoricVariableInstance targetEid = varQuery.variableName("targetEid").singleResult();
                                if (targetEid != null) {
                                    simOnly+=  "\r\n* New Owner's EID: " + targetEid.getValue();
                                }
                            }
                            if (status.equalsIgnoreCase("delete")) {
                                HistoricVariableInstance ticketNum = varQuery.variableName("ticketNum").singleResult();
                                if (ticketNum != null) {
                                    simOnly+=  "\r\n* MySupport Ticket: " + ticketNum.getValue();
                                }
                            }
                        }
                    } else {
                        simOnly += "\r\n" + wordings.get(processId + ".false");
                    }
                    simOnly += "\r\n\r\n";
                }
                elements.add(new Chunk(simOnly, normalFont));
                break;
            case "parkcardreturn":
                String parkCard = getModuleDescription(varQuery, processId, basicProp, "card");
                elements.add(new Chunk(parkCard, normalFont));
                break;
            case "mdppc":
            case "mdpmobile":
                String mdppc = String.valueOf(wordings.get(basicProp));
                HistoricVariableInstance pcTicket = varQuery.variableName("ticket").singleResult();
                if (pcTicket!= null) {
                    mdppc += "\r\n* MySupport Ticket: " + pcTicket.getValue();
                }
                mdppc += "\r\n\r\n";
                elements.add(new Chunk(mdppc, normalFont));
                break;
            default:
                elements.add(new Chunk(wordings.get(basicProp) + "\r\n\r\n", normalFont));
        }
        pdfPCell.addElement(elements);
    }

    private static String getModuleDescription(HistoricVariableInstanceQuery varQuery, String processId,
                                               String basicProp, String switchProp) {
        String desc = String.valueOf(wordings.get(basicProp));
        HistoricVariableInstance var = varQuery.variableName(switchProp).singleResult();
        if (var!= null) {
            desc += "\r\n" + wordings.get(processId + "." + var.getValue());
        }
        desc += "\r\n\r\n";
        return desc;
    }

    private static void addStatuContent(PdfPCell pdfPCell, MemberService service,
                                        HistoryService historyService, RequestItem requestItem,
                                        String employee, Font normalFont) {
        Paragraph elements = new Paragraph();
        elements.setMultipliedLeading(multiLine);
        // Search for end_time_ from ACT_HI_PROCINST, according to requestItem.itemInstanceId
        HistoricProcessInstance procInst = historyService.createHistoricProcessInstanceQuery()
                .processInstanceId(requestItem.getItemInstanceId())
                .singleResult();
        // No proc inst found
        if (procInst == null){
            elements.add(new Chunk("Could not find Module instance",normalFont));
            pdfPCell.addElement(elements);
            return ;
        }

        // try reading end_time_
        Date endTime = procInst.getEndTime();
        if (endTime == null){
            // module has not yet completed
            elements.add(new Chunk("This module didn't complete\n",normalFont));
            pdfPCell.addElement(elements);
            return ;
        }

        // search for historical tasks of given process
        List<HistoricTaskInstance> taskList = historyService.createHistoricTaskInstanceQuery()
                .processInstanceId(requestItem.getItemInstanceId())
                .orderByHistoricTaskInstanceEndTime()
                .desc()
                .list();
        List<String> approvers = new ArrayList<>();
        Date approveTime = null;
        List<String> skips = Arrays.asList("MVMBOT", employee.toUpperCase(Locale.ENGLISH));
        for (HistoricTaskInstance taskInst : taskList) {
            Date curEndTime = taskInst.getEndTime();
            if (approveTime == null || curEndTime.after(approveTime)) {
                approveTime = curEndTime;
            }
            String approveCropId = taskInst.getAssignee();
            if (StringUtils.isEmpty(approveCropId) ||
                    skips.contains(approveCropId.toUpperCase(Locale.ENGLISH))) {
                continue;
            }
            EmployeePI employeeInfo = service.getEmployeeInfo(approveCropId);
            approvers.add(employeeInfo.getCropName() + " (" + approveCropId + ")");
        }
        if (!approvers.isEmpty()) {
            elements.add(new Chunk("Approved by " + String.join(", ", approvers) + "\r\n", normalFont));
        }
        elements.add(new Chunk("Completed at " + DATE_FORMAT.format(approveTime), normalFont));
        pdfPCell.addElement(elements);
    }

    private static void addSignature() {
        PdfPTable table = new PdfPTable(2);
        table.setWidths(new int[] { 55, 45 });
        addTableCell("I have acknowledged above process and completed the checkout list.", table, normalFont,15);
        addTableCell("\r\n\r\nSignature by Employee:__________________ \r\n\r\n\r\n                             Date:__________________ \r\n\r\n",
                table, normalFont, 15);
        table.completeRow();

        elements.add(table);
    }

    private static void addTableCell(String content, PdfPTable table, Font font, int style) {
        addTableCell(content, table, font, style, Color.WHITE);
    }

    private static void addTableCell(String content, PdfPTable table, Font font, int style, Color bgColor) {
        String actual = StringUtils.isBlank(content) ? " " : content;
        actual = actual.replace(newLine, "\r\n");

        PdfPCell pdfPCell = new PdfPCell();
        pdfPCell.setBorder(style);
        pdfPCell.setBackgroundColor(bgColor);
        pdfPCell.setVerticalAlignment(pdfPCell.ALIGN_MIDDLE);

        Paragraph para = new Paragraph();
        para.setMultipliedLeading(multiLine);
        para.add(new Chunk(actual, font));

        pdfPCell.addElement(para);
        table.addCell(pdfPCell);
    }

}
