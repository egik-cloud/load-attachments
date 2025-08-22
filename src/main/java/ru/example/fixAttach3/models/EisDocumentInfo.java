package ru.example.fixAttach3.models;

import com.google.common.base.Strings;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EisDocumentInfo {
    private static final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    private final String id;
    private final String externalId;
    private final String name;
    private final String schemeVersion;
    private String number;
    private final Map<String, String> params = new HashMap<>();

    private byte[] sign;
    private String formatData;

    private List<XMLAttachment> xmlAttachmentList;

    public static EisDocumentInfo parse(InputStream stream) {
        try {
            org.w3c.dom.Document document = factory.newDocumentBuilder().parse(stream);

            XPath xPath = XPathFactory.newInstance().newXPath();

            String nodeName = xPath.compile("local-name(/*[1])").evaluate(document.getDocumentElement());

            if (nodeName.equals("export")) {
                return getExportEisDocumentInfo(xPath, document.getDocumentElement());
            }

            if (nodeName.equals("ФайлПакет")) {
                return getFilePackageEisDocumentInfo(xPath, document.getDocumentElement());
            }

            throw new RuntimeException(String.format("Неизвестный документ [%s]", nodeName));

        } catch (Exception e) {
            throw new RuntimeException("Ошибка разбора xml документа. " + e.getMessage(), e);
        }
    }

    public EisDocumentInfo(String name, String id, String externalId, String schemeVersion) {
        this.name = name;
        this.id = id;
        this.externalId = externalId;
        this.schemeVersion = schemeVersion;
    }

    public String getId() {
        return id;
    }

    public String getExternalId() {
        return externalId;
    }

    public Long entityId() {
        if (externalId == null || externalId.isEmpty()) {
            return null;
        }

        String[] parts = externalId.split("\\.");
        if (parts.length != 3) {
            return null;
        }

        if (!"krista" .equalsIgnoreCase(parts[0])) {
            return null;
        }

        try {
            return Long.parseLong(parts[2]);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public String getName() {
        return name;
    }

    public String getSchemeVersion() {
        return schemeVersion;
    }

    public String getFormatData() {
        return formatData;
    }

    public void setFormatData(String formatData) {
        this.formatData = formatData;
    }

    public byte[] getSign() {
        return sign;
    }

    public void setSign(byte[] sign) {
        this.sign = sign;
    }

    public Map<String, String> getParams() {
        return params;
    }

    public String getNumber() {
        return number;
    }

    public void setNumber(String number) {
        this.number = number;
    }

    private static EisDocumentInfo getExportEisDocumentInfo(XPath xPath, Node node) throws XPathExpressionException {
        Node element =
                (Node) xPath.compile("/*[local-name(.)='export']/*[1]")
                        .evaluate(node, XPathConstants.NODE);
        String name = xPath.compile("local-name(.)").evaluate(element);
        String schemeVersion = xPath.compile("@schemeVersion").evaluate(element);

        String id = xPath.compile("*[local-name(.)='id']").evaluate(element);
        String externalId = xPath.compile("*[local-name(.)='externalId']").evaluate(element);
        if (Strings.isNullOrEmpty(id)) {
            id = xPath.compile("*[local-name(.)='refId']").evaluate(element);
            externalId = xPath.compile("*[local-name(.)='refExternalId']").evaluate(element);
        }
        if (externalId != null && externalId.contains("krista")) {
            externalId = externalId.substring(externalId.lastIndexOf(".")+1);
        }
        if (Strings.isNullOrEmpty(id)) {//ZfcsContractProcedureCancel2015Type
            id = xPath.compile("*[local-name(.)='cancelledProcedureId']").evaluate(element);
        }

        EisDocumentInfo info = new EisDocumentInfo(name, id, externalId, schemeVersion);

        String number = xPath.compile("*[local-name(.)='commonInfo']/*[local-name(.)='number']").evaluate(element);
        if (Strings.isNullOrEmpty(number)) {//ZfcsContractProcedureCancel2015Type
            number = xPath.compile("*[local-name(.)='commonInfo']/*[local-name(.)='purchaseNumber']").evaluate(element);
        }
        info.setNumber(number);

        // Вытаскиваем все ноды с именем в котором содержиться attachmentInfo
        String expression = "//*[contains(name(), 'attachment')]";
        NodeList nodeList = (NodeList) xPath.compile(expression).evaluate(element, XPathConstants.NODESET);
        // Итерация по NodeList и вывод узлов
        for (int i = 0; i < nodeList.getLength(); i++) {
            XMLAttachment attachment = new XMLAttachment(
                    xPath.compile("*[local-name(.)='url']").evaluate(nodeList.item(i)),
                    xPath.compile("*[local-name(.)='fileName']").evaluate(nodeList.item(i)),
                    xPath.compile("*[local-name(.)='fileFingerPrint']").evaluate(nodeList.item(i)),
                    xPath.compile("*[local-name(.)='publishedContentId']").evaluate(nodeList.item(i))
            );
            info.getXmlAttachmentList().add(attachment);
        }
        return info;
    }

    private static EisDocumentInfo getFilePackageEisDocumentInfo(XPath xPath, Node node) throws XPathExpressionException {
        String id = xPath.compile("@ИдОбъект").evaluate(node);
        String schemeVersion = xPath.compile("@ВерсФорм").evaluate(node);
        return new EisDocumentInfo("Документ", id, null, schemeVersion);
    }

    public List<XMLAttachment> getXmlAttachmentList() {
        if (xmlAttachmentList == null) {
            xmlAttachmentList = new ArrayList<>();
        }
        return xmlAttachmentList;
    }

    public void setXmlAttachmentList(List<XMLAttachment> xmlAttachmentList) {
        this.xmlAttachmentList = xmlAttachmentList;
    }
}
