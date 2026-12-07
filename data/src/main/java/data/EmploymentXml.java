package data;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

    /*          XML-обработчик          */
public final class EmploymentXml {
    private static final String NO_DOCTYPE =
            "http://apache.org/xml/features/disallow-doctype-decl";
    private final Schema schema;
    public EmploymentXml(Path xsd) throws SAXException {
        var factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
        factory.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        schema = factory.newSchema(xsd.toFile());
    }

    public void validate(Path xml)
            throws ParserConfigurationException, SAXException, IOException {
        scan(xml, record -> {});
    }

    public List<EmploymentRecordData> read(Path xml)
            throws ParserConfigurationException, SAXException, IOException {
        var records = new ArrayList<EmploymentRecordData>();
        scan(xml, records::add);
        return List.copyOf(records);
    }

    /*          SAX          */
    public SalarySummary summarize(Path xml, String employer)
            throws ParserConfigurationException, SAXException, IOException {
        if (employer == null || employer.isBlank()) {
            throw new IllegalArgumentException("Укажи название работодателя");
        }
        var totals = new Totals();
        scan(xml, record -> {
            if (record.employer().equalsIgnoreCase(employer.strip())) {
                totals.count++;
                totals.total = totals.total.add(record.monthlySalary());
            }
        });
        return new SalarySummary(totals.count, totals.total);
    }
        private void scan(Path xml, Consumer<EmploymentRecordData> useRecord)
                throws ParserConfigurationException, SAXException, IOException {
            var factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setSchema(schema);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature(NO_DOCTYPE, true);
            var parser = factory.newSAXParser();
            parser.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            parser.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            parser.parse(xml.toFile(), new StrictHandler() {
                @Override
                public void startElement(String uri, String name, String qName, Attributes a)
                        throws SAXException {
                    if (!"record".equals(name)) {
                        return;
                    }
                    EmploymentRecordData record;
                    try {
                        String end = a.getValue("endDate");
                        record = new EmploymentRecordData(
                                Integer.parseInt(a.getValue("id").strip()),
                                a.getValue("employer"), a.getValue("position"),
                                LocalDate.parse(a.getValue("startDate").strip()),
                                end == null ? null : LocalDate.parse(end.strip()),
                                new BigDecimal(a.getValue("monthlySalary").strip()));
                    } catch (IllegalArgumentException | DateTimeException
                             | NullPointerException e) {
                        throw new SAXException("Некорректная запись id=" + a.getValue("id"), e);
                    }
                    useRecord.accept(record);
                }
            });
        }

    /*          DOM и XSLT          */
    public void updateSalary(Path input, Path output, int id, BigDecimal salary)
            throws ParserConfigurationException, SAXException, IOException,
            TransformerException {
        String amount = EmploymentRecordData.salary(salary).toPlainString();
        Document document = parseDocument(input);
        NodeList records = document.getElementsByTagName("record");
        for (int i = 0; i < records.getLength(); i++) {
            Element record = (Element) records.item(i);
            if (Integer.parseInt(record.getAttribute("id").strip()) == id) {
                record.setAttribute("monthlySalary", amount);
                var validator = schema.newValidator();
                validator.validate(new DOMSource(document));
                var transformer = transformerFactory().newTransformer();
                transformer.transform(new DOMSource(document),
                        new StreamResult(output.toFile()));
                return;
            }
        }
        throw new IllegalArgumentException("Запись с ID " + id + " не найдена");
    }
    public void writeReport(Path input, Path xslt, Path output)
            throws ParserConfigurationException, SAXException, IOException,
            TransformerException {
        Document document = parseDocument(input);
        var transformer = transformerFactory().newTransformer(new StreamSource(xslt.toFile()));
        transformer.transform(new DOMSource(document), new StreamResult(output.toFile()));
    }

    /*          Натсройки парсеров          */
    private Document parseDocument(Path xml)
            throws ParserConfigurationException, SAXException, IOException {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setSchema(schema);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature(NO_DOCTYPE, true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        var builder = factory.newDocumentBuilder();
        builder.setErrorHandler(new StrictHandler());
        return builder.parse(xml.toFile());
    }
    private static TransformerFactory transformerFactory() throws TransformerException {
        var factory = TransformerFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
        return factory;
    }
    public record SalarySummary(int count, BigDecimal total) {}
    private static final class Totals {
        private int count;
        private BigDecimal total = new BigDecimal("0.00");
    }
    private static class StrictHandler extends DefaultHandler {
        @Override
        public void error(SAXParseException error) throws SAXException {
            throw error;
        }
        @Override
        public void fatalError(SAXParseException error) throws SAXException {
            throw error;
        }
    }
}