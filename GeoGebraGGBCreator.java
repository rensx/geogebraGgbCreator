import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.Document;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.StringWriter;
import java.util.StringJoiner;
import java.io.FileWriter;

import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.Files;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.net.URI;
import java.nio.file.FileSystem;
import java.nio.file.StandardOpenOption;

import java.io.FileInputStream;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Enumeration;
import java.util.zip.ZipOutputStream;
public class GeoGebraGGBCreator {

    // --- GGB Scriptor Part ---
    private static final String SCRIPT_SEPARATOR = "&#xa;";
    private static final String QUOTE = "&quot;";
    private static StringJoiner scriptBuilder = new StringJoiner(SCRIPT_SEPARATOR);

    /**
     * 主方法：生成脚本并更新XML文件。
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        String templateXmlFile = "geogebra_template.xml";
        String outputXmlFile = "geogebra.xml";
        String outputGGBFile = "geogebra.ggb";

        String drawButtonLabel = "draw";
//            updateGgbScript(templateXmlFile, outputXmlFile,outputGGBFile, drawButtonLabel, finalScript);

        createTemplateXMLFile(templateXmlFile);

        System.out.println("正在生成GGBscript...");

        // --- 综合示例：寻找三角形的外心 ---
        addScript("Txt_1 = Text(\"双垂模型\", (1.5, 15))\nTitle2 = Text(\"角平分线常见模型\", (6.5, 18))");
        // 1. 创建三角形的三个顶点
        createPoint("A", -3, 1);//, "A", 1);
        createPoint("B", 4, 2);//, "B", 1);
        createPoint("C", 1, 6);//, "C", 1);
        setLayer("A", 7);
        setCoords("A", -3.5, 1.5);
        setColor("A", "#80fe00ab");

        // 2. 用线段连接顶点构成三角形
        createSegment("segAB", "A", "B");
        createSegment("segBC", "B", "C");
        createSegment("segCA", "C", "A");

        // 3. (新增) 创建两条边的中垂线
        createPerpendicularBisector("pBisectorAB", "A", "B");
        createPerpendicularBisector("pBisectorBC", "B", "C");

        // 4. 设置中垂线的样式
        setLineThickness("pBisectorAB", 1);
        setLineThickness("pBisectorBC", 1);

        // 5. (新增) 找到两条中垂线的交点，即为三角形外心
        createIntersectPoint("O", "pBisectorAB", "pBisectorBC");
        setCaption("O", "外心");
        setColor("O", 255, 0, 0); // 色

        // 6. 画出外接圆
        createCircle("circumcircle", "O", "A"); // 圆心O，经过点
        setLineThickness("circumcircle", 1);
        setColor("circumcircle", 200, 200, 200); // 色

        // --- 其他新增命令演示 ---

        // 7. (新增) 创建AC边的中点
        createMidpoint("M_AC", "A", "C");
        setCaption("M_AC", "M");

        // 8. (新增) 创建一个经过B点的、垂直于AC的线（高线）
        createPerpendicularLine("h_B", "B", "segCA");

        // 9. (新增) 创建角B的角平分线
        createAngleBisector("angleBisectorB", "A", "B", "C");


        String finalScript = scriptBuilder.toString();
        System.out.println("--- 生成的脚本 ---");
        System.out.println(finalScript.replace(SCRIPT_SEPARATOR, "\n").replace(QUOTE, "\""));
        System.out.println("--------------------");

        try {
            System.out.println("\n正在更新 " + templateXmlFile + "...");
            updateGgbScript(templateXmlFile, outputXmlFile,outputGGBFile, drawButtonLabel, finalScript);
            System.out.println("成功创建 " + outputXmlFile + "！");

        } catch (Exception e) {
            System.err.println("更新XML文件时出错: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public static void updateGgbScript(String inputPath, String outputPath, String outputGGBFile,String buttonLabel, String script) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.parse(new File(inputPath));

        NodeList elementNodes = doc.getElementsByTagName("element");
        Node ggbScriptNode = null;

        for (int i = 0; i < elementNodes.getLength(); i++) {
            Node node = elementNodes.item(i);
            if (node.getNodeType() == Node.ELEMENT_NODE) {
                Element element = (Element) node;
                if (element.getAttribute("type").equals("button") && element.getAttribute("label").equals(buttonLabel)) {
                    NodeList childNodes = element.getChildNodes();
                    for (int j = 0; j < childNodes.getLength(); j++) {
                        if ("ggbscript".equals(childNodes.item(j).getNodeName())) {
                            ggbScriptNode = childNodes.item(j);
                            break;
                        }
                    }
                    break;
                }
            }
        }

        if (ggbScriptNode != null) {
            ((Element) ggbScriptNode).setAttribute("val", script);
        } else {
            throw new RuntimeException("在XML中未找到 label='" + buttonLabel + "' 的按钮或其下的 <ggbscript> 标签。");
        }

        TransformerFactory transformerFactory = TransformerFactory.newInstance();
        Transformer transformer = transformerFactory.newTransformer();
        transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no");
        transformer.setOutputProperty(OutputKeys.INDENT, "no");

        StringWriter writer = new StringWriter();
        transformer.transform(new DOMSource(doc), new StreamResult(writer));

        String xmlString = writer.toString();
        String correctedXmlString = xmlString.replace("&amp;#xa;", SCRIPT_SEPARATOR)
                                    .replace("&amp;quot;", QUOTE);

        try (FileWriter fileWriter = new FileWriter(outputPath)) {
            fileWriter.write(correctedXmlString);
        } finally {
            createGGB(outputPath, outputGGBFile);

            /*Map<String, String> env = new HashMap<>();
            env.put("create", "true");

            Path path = Paths.get("template.ggb");
            URI uri = URI.create("jar:" + path.toUri());

            try (FileSystem fs = FileSystems.newFileSystem(uri, env)) {
                Path nf = fs.getPath("geogebra.xml");
                Files.write(nf, Files.readAllBytes(Paths.get("geogebra.xml")), StandardOpenOption.CREATE);
            }*/
        }
    }

    public static void createGGB(String sourceFile, String outFile)throws IOException {
        FileOutputStream fos = new FileOutputStream(outFile);
        ZipOutputStream zipOut = new ZipOutputStream(fos);

        File fileToZip = new File(sourceFile);
        FileInputStream fis = new FileInputStream(fileToZip);
        ZipEntry zipEntry = new ZipEntry(fileToZip.getName());
        zipOut.putNextEntry(zipEntry);

        byte[] bytes = new byte[1024];
        int length;
        while ((length = fis.read(bytes)) >= 0) {
            zipOut.write(bytes, 0, length);
        }

        zipOut.close();
        fis.close();
        fos.close();

    }
    public static void addScript(String script) {scriptBuilder.add(script);}
    // --- 基础 GGBscript 生成方法 ---
    public static void createPoint(String name, double x, double y, String caption, int layer) {
        scriptBuilder.add(String.format("%s=(%.2f,%.2f)%sSetLabelMode(%s,3)%sSetCaption(%s,%s%s%s)%sShowLabel(%s,true)%sSetLayer(%s,%d)", name, x, y, SCRIPT_SEPARATOR, name, SCRIPT_SEPARATOR, name, QUOTE, caption, QUOTE, SCRIPT_SEPARATOR, name, SCRIPT_SEPARATOR, name, layer));
    }
    public static void createPoint(String name, double x, double y) {
        scriptBuilder.add(String.format("%s=(%.2f,%.2f)", name, x, y));
        //scriptBuilder.add(String.format("%s=(%.2f,%.2f)%sSetLabelMode(%s,3)%sSetCaption(%s,%s%s%s)%sShowLabel(%s,true)%sSetLayer(%s,%d)",name, x, y, SCRIPT_SEPARATOR, name, SCRIPT_SEPARATOR, name, QUOTE, caption, QUOTE, SCRIPT_SEPARATOR, name, SCRIPT_SEPARATOR, name, layer));
    }
    public static void createSegment(String name, String point1, String point2) { scriptBuilder.add(String.format("%s=Segment(%s,%s)", name, point1, point2));}
    public static void createLine(String name, String point1, String point2) { scriptBuilder.add(String.format("%s=Line(%s,%s)", name, point1, point2));}
    public static void createCircle(String name, String centerPoint, String pointOnCircle) { scriptBuilder.add(String.format("%s=Circle(%s,%s)", name, centerPoint, pointOnCircle));}
    public static void createPolygon(String name, String... points) {
        StringJoiner joiner = new StringJoiner(",");
        for (String point : points) { joiner.add(point); }
        scriptBuilder.add(String.format("%s=Polygon(%s)", name, joiner.toString()));
    }

    // --- 【新增】作图命令 ---
    public static void createPerpendicularLine(String name, String point, String line) { scriptBuilder.add(String.format("%s=PerpendicularLine(%s,%s)", name, point, line));}
    public static void createPerpendicularBisector(String name, String point1, String point2) { scriptBuilder.add(String.format("%s=PerpendicularBisector(%s,%s)", name, point1, point2));}
    public static void createAngleBisector(String name, String point1, String vertex, String point2) { scriptBuilder.add(String.format("%s=AngleBisector(%s,%s,%s)", name, point1, vertex, point2));}
    public static void createIntersectPoint(String name, String obj1, String obj2) { scriptBuilder.add(String.format("%s=Intersect(%s,%s)", name, obj1, obj2));}
    public static void createMidpoint(String name, String point1, String point2) { scriptBuilder.add(String.format("%s=Midpoint(%s,%s)", name, point1, point2));}

    // --- 几何变换命令 ---
    public static void translate(String newObjName, String originalObj, String vectorPoint) { scriptBuilder.add(String.format("%s=Translate(%s,Vector(%s))", newObjName, originalObj, vectorPoint));}
    public static void rotate(String newObjName, String originalObj, String angle, String pivotPoint) { scriptBuilder.add(String.format("%s=Rotate(%s,%s,%s)", newObjName, originalObj, angle, pivotPoint));}
    public static void reflect(String newObjName, String originalObj, String lineOrPoint) { scriptBuilder.add(String.format("%s=Reflect(%s,%s)", newObjName, originalObj, lineOrPoint));}
    public static void dilate(String newObjName, String originalObj, double factor, String centerPoint) { scriptBuilder.add(String.format("%s=Dilate(%s,%.2f,%s)", newObjName, originalObj, factor, centerPoint));}

    // --- 对象属性设置命令 ---
    public static void setColor(String objName, String AARRGGBB) {scriptBuilder.add(String.format("SetColor(%s,%s%s%s)", objName, QUOTE, AARRGGBB, QUOTE));}
    public static void setColor(String objName, int red, int green, int blue) { scriptBuilder.add(String.format("SetColor(%s,%d,%d,%d)", objName, red, green, blue));}
    public static void setLineThickness(String objName, int thickness) { scriptBuilder.add(String.format("SetLineStyle(%s,%d)", objName, thickness));}
    public static void setCaption(String objName, String caption) { scriptBuilder.add(String.format("SetCaption(%s,%s%s%s)", objName, QUOTE, caption, QUOTE));}
    public static void showLabel(String objName, boolean show) { scriptBuilder.add(String.format("ShowLabel(%s,%b)", objName, show));}
    public static void setLayer(String objName, int layer) {scriptBuilder.add(String.format("SetLayer(%s,%d)", objName, layer));}
    public static void setLabelMode(String objName, int layer) {scriptBuilder.add(String.format("SetLabelMode(%s,%d)", objName, layer));}
    public static void setCoords(String objName, double... xyzs) {StringJoiner joiner = new StringJoiner(","); for (double xyz : xyzs) { joiner.add(String.valueOf(xyz)); }; scriptBuilder.add(String.format("SetCoords(%s,%s)", objName, joiner.toString()));}
    public static void setLineStyle(String objName, int style) {scriptBuilder.add(String.format("SetLineStyle(%s,%d)", objName, style));}
    public static void setPointStyle(String objName, int style) {scriptBuilder.add(String.format("SetPointStyle(%s,%d)", objName, style));}
    public static void rotateText(String objName, double angle) {scriptBuilder.add(String.format("RotateText(%s,%.3f)", objName, angle));}

    public static void hideLayer(int layer) {scriptBuilder.add(String.format("HideLayer(%d)", layer));}
    public static void showLayer(int layer) {scriptBuilder.add(String.format("ShowLayer(%d)", layer));}


    private static void createTemplateXMLFile(String filename) {
        File file = new File(filename);
        if (!file.exists()) {
            System.out.println("模板文件 " + filename + " 不存在，正在创建...");
            String content = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                             "<geogebra format=\"5.0\" version=\"5.2.878.0\" app=\"classic\" platform=\"d\" id=\"c283b250-98f9-409d-8e9d-855fa84bde6e\"  xsi:noNamespaceSchemaLocation=\"http://www.geogebra.org/apps/xsd/ggb.xsd\" xmlns=\"\" xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" >\n" +
                             "<gui>\n" +
                             "    <window width=\"1550\" height=\"830\" />\n" +
                             "    <perspectives>\n" +
                             "<perspective id=\"tmp\">\n" +
                             "    <panes>\n" +
                             "        <pane location=\"\" divider=\"0.12903225806451613\" orientation=\"1\" />\n" +
                             "    </panes>\n" +
                             "    <views>\n" +
                             "        <view id=\"4097\" visible=\"false\" inframe=\"false\" stylebar=\"true\" location=\"1,1,1,1\" size=\"400\" window=\"100,100,700,550\" />\n" +
                             "        <view id=\"512\" toolbar=\"0 | 1 501 5 19 , 67 | 2 15 45 18 , 7 37 | 514 3 9 , 13 44 , 47 | 16 51 | 551 550 11 ,  20 22 21 23 , 55 56 57 , 12 | 69 | 510 511 , 512 513 | 533 531 , 534 532 , 522 523 , 537 536 , 535 , 538 | 521 520 | 36 , 38 49 560 | 571 30 29 570 31 33 | 17 | 540 40 41 42 , 27 28 35 , 6 , 502\" visible=\"false\" inframe=\"false\" stylebar=\"false\" location=\"1,1,1\" size=\"500\" window=\"100,100,600,400\" />\n" +
                             "        <view id=\"4\" toolbar=\"0 || 2020 , 2021 , 2022 , 66 || 2001 , 2003 , 2002 , 2004 , 2005 || 2040 , 2041 , 2042 , 2044 , 2043\" visible=\"false\" inframe=\"false\" stylebar=\"false\" location=\"1,1\" size=\"300\" window=\"100,100,600,400\" />\n" +
                             "        <view id=\"8\" toolbar=\"1001 | 1002 | 1003  || 1005 | 1004 || 1006 | 1007 | 1010 || 1008 1009 || 66 68 || 6\" visible=\"false\" inframe=\"false\" stylebar=\"false\" location=\"1,3\" size=\"300\" window=\"100,100,600,400\" />\n" +
                             "        <view id=\"1\" visible=\"true\" inframe=\"false\" stylebar=\"false\" location=\"1\" size=\"1320\" window=\"100,100,600,400\" />\n" +
                             "        <view id=\"2\" visible=\"true\" inframe=\"false\" stylebar=\"false\" location=\"3\" size=\"200\" tab=\"ALGEBRA\" window=\"100,100,600,400\" />\n" +
                             "        <view id=\"16\" visible=\"false\" inframe=\"false\" stylebar=\"false\" location=\"1\" size=\"150\" window=\"50,50,500,500\" />\n" +
                             "        <view id=\"32\" visible=\"false\" inframe=\"false\" stylebar=\"true\" location=\"1\" size=\"150\" window=\"50,50,500,500\" />\n" +
                             "        <view id=\"64\" visible=\"false\" inframe=\"false\" stylebar=\"false\" location=\"1\" size=\"150\" window=\"50,50,500,500\" />\n" +
                             "        <view id=\"70\" visible=\"false\" inframe=\"false\" stylebar=\"true\" location=\"1\" size=\"150\" window=\"50,50,500,500\" />\n" +
                             "    </views>\n" +
                             "    <toolbar show=\"true\" items=\"0 39 73 62 | 1 501 67 , 5 19 , 72 75 76 | 2 15 45 , 18 65 , 7 37 | 4 3 8 9 , 13 44 , 58 , 47 | 16 51 64 , 70 | 10 34 53 11 , 24  20 22 , 21 23 | 55 56 57 , 12 | 36 46 , 38 49  50 , 71  14  68 | 30 29 54 32 31 33 | 25 17 26 60 52 61 | 40 41 42 , 27 28 35 , 6\" position=\"1\" help=\"false\" />\n" +
                             "    <input show=\"true\" cmd=\"true\" top=\"algebra\" />\n" +
                             "    <dockBar show=\"true\" east=\"true\" />\n" +
                             "</perspective>\n" +
                             "    </perspectives>\n" +
                             "    <labelingStyle  val=\"0\"/>\n" +
                             "    <font  size=\"16\"/>\n" +
                             "</gui>\n" +
                             "<euclidianView>\n" +
                             "    <viewNumber viewNo=\"1\"/>\n" +
                             "    <size  width=\"1320\" height=\"653\"/>\n" +
                             "    <coordSystem xZero=\"214.99999999999997\" yZero=\"314.99999999999994\" scale=\"49.99999999999999\" yscale=\"49.99999999999999\"/>\n" +
                             "    <evSettings axes=\"true\" grid=\"true\" gridIsBold=\"false\" pointCapturing=\"3\" rightAngleStyle=\"1\" checkboxSize=\"26\" gridType=\"3\"/>\n" +
                             "    <bgColor r=\"255\" g=\"255\" b=\"255\"/>\n" +
                             "    <axesColor r=\"37\" g=\"37\" b=\"37\"/>\n" +
                             "    <gridColor r=\"192\" g=\"192\" b=\"192\"/>\n" +
                             "    <lineStyle axes=\"1\" grid=\"0\"/>\n" +
                             "    <axis id=\"0\" show=\"true\" label=\"\" unitLabel=\"\" tickStyle=\"1\" showNumbers=\"true\"/>\n" +
                             "    <axis id=\"1\" show=\"true\" label=\"\" unitLabel=\"\" tickStyle=\"1\" showNumbers=\"true\"/>\n" +
                             "</euclidianView>\n" +
                             "<algebraView>\n" +
                             "    <mode val=\"3\"/>\n" +
                             "</algebraView>\n" +
                             "<kernel>\n" +
                             "    <continuous val=\"false\"/>\n" +
                             "    <usePathAndRegionParameters val=\"true\"/>\n" +
                             "    <decimals val=\"2\"/>\n" +
                             "    <angleUnit val=\"degree\"/>\n" +
                             "    <algebraStyle val=\"0\" spreadsheet=\"0\"/>\n" +
                             "    <coordStyle val=\"0\"/>\n" +
                             "</kernel>\n" +
                             "<tableview min=\"0.0\" max=\"0.0\" step=\"0.0\"/>\n" +
                             "<scripting blocked=\"false\" disabled=\"false\"/>\n" +
                             "<construction title=\"\" author=\"\" date=\"\">\n" +
                             "<element type=\"button\" label=\"draw\">\n" +
                             "    <show object=\"true\" label=\"true\"/>\n" +
                             "    <layer val=\"0\"/>\n" +
                             "    <labelOffset x=\"50\" y=\"36\"/>\n" +
                             "    <ggbscript val=\"\"/>\n" +
                             "</element>\n" +
                             "</construction>\n" +
                             "</geogebra>\n";
            try {
                Files.write(Paths.get(filename), content.getBytes());
            } catch (Exception e) {
                System.err.println("创建模板文件失败: " + e.getMessage());
            }
        }
    }


}
