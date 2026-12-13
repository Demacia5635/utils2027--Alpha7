package first.demacia.utils.log;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.Color;
import java.awt.Font;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.*;
import java.util.List;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class CreateLogXlsx {
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            e.printStackTrace();
        }

        SwingUtilities.invokeLater(() -> {
            CreateLogFrame app = new CreateLogFrame();
            app.setVisible(true);
        });
    }
}

class CreateLogFrame extends JFrame {
    private JTextField filePathField;
    private JList<String> groupListModel;
    private DefaultListModel<String> listModel = new DefaultListModel<>();
    private JTextArea msgArea = new JTextArea();
    private JButton exportButton;

    private Map<String, List<LogReader.Entry>> loadedGroups = null;
    private static CreateLogFrame instance = null;

    public CreateLogFrame() {
        super("WPILog to Excel Exporter (.xlsx)");
        instance = this;

        setSize(1100, 750);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();

        JPanel topPanel = new JPanel(new BorderLayout(10, 0));
        topPanel.setBorder(BorderFactory.createTitledBorder("Log Source & Action"));

        filePathField = new JTextField();
        filePathField.setEditable(false);
        filePathField.setBackground(Color.WHITE);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        JButton openFileBtn = new JButton("Open WPILOG");
        exportButton = new JButton("Export to Excel (.xlsx)");
        exportButton.setEnabled(false);

        openFileBtn.addActionListener(e -> loadLog());
        exportButton.addActionListener(e -> exportToExcel());

        buttonPanel.add(openFileBtn);
        buttonPanel.add(exportButton);

        topPanel.add(filePathField, BorderLayout.CENTER);
        topPanel.add(buttonPanel, BorderLayout.EAST);

        gbc.gridx = 0; gbc.gridy = 0;
        gbc.weightx = 1.0; gbc.weighty = 0.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(10, 10, 5, 10);
        add(topPanel, gbc);

        groupListModel = new JList<>(listModel);
        groupListModel.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        groupListModel.setBorder(BorderFactory.createTitledBorder("Loaded Log Groups"));
        JScrollPane listScroll = new JScrollPane(groupListModel);

        gbc.gridx = 0; gbc.gridy = 1;
        gbc.weightx = 1.0; gbc.weighty = 1.0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.insets = new Insets(5, 10, 5, 10);
        add(listScroll, gbc);

        msgArea.setEditable(false);
        msgArea.setFont(new Font("Consolas", Font.PLAIN, 12));
        JScrollPane msgPane = new JScrollPane(msgArea, JScrollPane.VERTICAL_SCROLLBAR_ALWAYS, JScrollPane.HORIZONTAL_SCROLLBAR_ALWAYS);
        msgPane.setBorder(BorderFactory.createTitledBorder("Console"));
        msgPane.setPreferredSize(new Dimension(100, 150));

        gbc.gridx = 0; gbc.gridy = 2;
        gbc.weightx = 1.0; gbc.weighty = 0.25;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.insets = new Insets(5, 10, 10, 10);
        add(msgPane, gbc);

        msg("Ready. Click 'Open WPILOG' to begin.");
    }

    private void loadLog() {
        new Thread(() -> {
            try {
                msg("Opening file explorer...");
                loadedGroups = LogReader.getGroups(false, null);

                SwingUtilities.invokeLater(() -> {
                    listModel.clear();
                    if (loadedGroups != null && !loadedGroups.isEmpty()) {
                        List<String> sortedKeys = new ArrayList<>(loadedGroups.keySet());
                        Collections.sort(sortedKeys);
                        for (String key : sortedKeys) {
                            listModel.addElement(key + " (" + loadedGroups.get(key).size() + " entries)");
                        }
                        filePathField.setText("WPILOG File Loaded Successfully");
                        exportButton.setEnabled(true);
                        msg("Successfully loaded " + loadedGroups.size() + " log groups.");
                    } else {
                        filePathField.setText("No groups found");
                        exportButton.setEnabled(false);
                        msg("Warning: No log groups found in the file.");
                    }
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    msg("Error loading log file: " + e.getMessage());
                    filePathField.setText("Error loading file");
                    exportButton.setEnabled(false);
                });
            }
        }).start();
    }

    private void exportToExcel() {
        if (loadedGroups == null || loadedGroups.isEmpty()) {
            msg("No data available to export.");
            return;
        }

        try {
            String savePath = selectSaveFileFromComputer("RobotLogExport.xlsx");
            
            if (savePath != null && !savePath.trim().isEmpty()) {
                if (!savePath.toLowerCase().endsWith(".xlsx")) {
                    savePath += ".xlsx";
                }

                final String finalPath = savePath;
                new Thread(() -> {
                    try {
                        msg("Generating Excel file at: " + finalPath + " ...");
                        createXlsxFile(finalPath, loadedGroups);
                        msg("Excel file successfully created and saved!");
                        SwingUtilities.invokeLater(() -> 
                            JOptionPane.showMessageDialog(this, "Excel file exported successfully!\n" + finalPath, "Success", JOptionPane.INFORMATION_MESSAGE)
                        );
                    } catch (Exception e) {
                        msg("Error generating Excel file: " + e.getMessage());
                        e.printStackTrace();
                        SwingUtilities.invokeLater(() -> 
                            JOptionPane.showMessageDialog(this, "Error exporting Excel: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE)
                        );
                    }
                }).start();
            }
        } catch (Exception e) {
            msg("Export cancelled or failed: " + e.getMessage());
        }
    }

    private String selectSaveFileFromComputer(String defaultFileName) throws IOException {
        if (GraphicsEnvironment.isHeadless()) {
            throw new UnsupportedOperationException("Cannot open GUI file picker in a headless environment.");
        }

        String userHome = System.getProperty("user.home");
        String initialPath = userHome + "/Downloads";
        File initialDir = new File(initialPath);
        String escapedPath = initialDir.exists() ? initialDir.getAbsolutePath().replace("\\", "\\\\") : "";

        String psScript = "$showDialog = New-Object System.Windows.Forms.SaveFileDialog;" +
                          "$showDialog.InitialDirectory = '" + escapedPath + "';" +
                          "$showDialog.FileName = '" + defaultFileName + "';" +
                          "$showDialog.Filter = 'Excel Workbooks (*.xlsx)|*.xlsx';" +
                          "$showDialog.Title = 'Save Excel File';" +
                          "$showDialog.OverwritePrompt = $true;" +
                          "$result = $showDialog.ShowDialog();" +
                          "if ($result -eq 'OK') { Write-Output $showDialog.FileName }";

        try {
            ProcessBuilder pb = new ProcessBuilder(
                "powershell", 
                "-NoProfile", 
                "-Command", 
                "[void][System.Reflection.Assembly]::LoadWithPartialName('System.Windows.Forms'); " + psScript
            );
            Process process = pb.start();

            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String selectedPath = reader.readLine();
            process.waitFor();

            if (selectedPath != null && !selectedPath.trim().isEmpty()) {
                return selectedPath.trim();
            } else {
                return null;
            }
        } catch (Exception e) {
            return fallbackSaveFileChooser(defaultFileName);
        }
    }

    private String fallbackSaveFileChooser(String defaultFileName) throws IOException {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Save Excel File");
        fileChooser.setSelectedFile(new File(defaultFileName));
        fileChooser.setFileFilter(new FileNameExtensionFilter("Excel Workbooks (*.xlsx)", "xlsx"));
        fileChooser.setPreferredSize(new Dimension(1000, 650));

        int userSelection = fileChooser.showSaveDialog(this);
        if (userSelection == JFileChooser.APPROVE_OPTION) {
            return fileChooser.getSelectedFile().getAbsolutePath();
        } else {
            throw new IOException("Excel file save was cancelled by the user.");
        }
    }

    private void createXlsxFile(String filePath, Map<String, List<LogReader.Entry>> groups) throws IOException {
        Set<String> usedSheetNames = new HashSet<>();
        List<String> sheetNames = new ArrayList<>();

        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(filePath), StandardCharsets.UTF_8)) {
            for (Map.Entry<String, List<LogReader.Entry>> groupEntry : groups.entrySet()) {
                String groupName = groupEntry.getKey();
                List<LogReader.Entry> entries = groupEntry.getValue();

                String sheetName = sanitizeAndUniqueSheetName(groupName.isEmpty() ? "General" : groupName, usedSheetNames);
                sheetNames.add(sheetName);

                int colIndex = 1;
                Map<String, Integer> entryColMap = new HashMap<>();
                for (LogReader.Entry entry : entries) {
                    entryColMap.put(entry.name, colIndex);
                    colIndex++;
                }

                Map<Long, Map<String, Object>> timeDataMap = new TreeMap<>();
                for (LogReader.Entry entry : entries) {
                    for (LogReader.EntryPoint point : entry.data) {
                        timeDataMap.computeIfAbsent(point.time, k -> new HashMap<>()).put(entry.name, point.value);
                    }
                }

                zip.putNextEntry(new ZipEntry("xl/worksheets/sheet" + sheetNames.size() + ".xml"));
                Writer w = new OutputStreamWriter(zip, StandardCharsets.UTF_8);
                w.write("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>");

                w.write("<row r=\"1\">" + cellXml("A1", "Timestamp (us)"));
                int h = 1;
                for (LogReader.Entry entry : entries) {
                    w.write(cellXml(colName(h) + "1", entry.name));
                    h++;
                }
                w.write("</row>");

                int rowIndex = 2;
                for (Map.Entry<Long, Map<String, Object>> rowEntry : timeDataMap.entrySet()) {
                    Map<Integer, Object> cells = new TreeMap<>();
                    for (Map.Entry<String, Object> valEntry : rowEntry.getValue().entrySet()) {
                        Integer cIdx = entryColMap.get(valEntry.getKey());
                        if (cIdx != null && valEntry.getValue() != null) {
                            cells.put(cIdx, valEntry.getValue());
                        }
                    }

                    w.write("<row r=\"" + rowIndex + "\">" + cellXml("A" + rowIndex, rowEntry.getKey()));
                    for (Map.Entry<Integer, Object> cell : cells.entrySet()) {
                        w.write(cellXml(colName(cell.getKey()) + rowIndex, cell.getValue()));
                    }
                    w.write("</row>");
                    rowIndex++;
                }

                w.write("</sheetData></worksheet>");
                w.flush();
                zip.closeEntry();
            }

            StringBuilder contentTypes = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>");
            StringBuilder workbook = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>");
            StringBuilder workbookRels = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");

            for (int i = 1; i <= sheetNames.size(); i++) {
                contentTypes.append("<Override PartName=\"/xl/worksheets/sheet" + i + ".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
                workbook.append("<sheet name=\"" + xmlEscape(sheetNames.get(i - 1)) + "\" sheetId=\"" + i + "\" r:id=\"rId" + i + "\"/>");
                workbookRels.append("<Relationship Id=\"rId" + i + "\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet" + i + ".xml\"/>");
            }

            contentTypes.append("</Types>");
            workbook.append("</sheets></workbook>");
            workbookRels.append("</Relationships>");

            writeZipText(zip, "[Content_Types].xml", contentTypes.toString());
            writeZipText(zip, "_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>");
            writeZipText(zip, "xl/workbook.xml", workbook.toString());
            writeZipText(zip, "xl/_rels/workbook.xml.rels", workbookRels.toString());
        }
    }

    private void writeZipText(ZipOutputStream zip, String name, String text) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(text.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private String colName(int index) {
        StringBuilder sb = new StringBuilder();
        int n = index + 1;
        while (n > 0) {
            int rem = (n - 1) % 26;
            sb.insert(0, (char) ('A' + rem));
            n = (n - 1) / 26;
        }
        return sb.toString();
    }

    private String xmlEscape(String s) {
        return s.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]", "")
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private String cellXml(String ref, Object val) {
        if (val instanceof Boolean) {
            return "<c r=\"" + ref + "\" t=\"b\"><v>" + ((Boolean) val ? "1" : "0") + "</v></c>";
        }
        if (val instanceof Number) {
            double d = ((Number) val).doubleValue();
            if (!Double.isNaN(d) && !Double.isInfinite(d)) {
                String num = (val instanceof Long || val instanceof Integer || val instanceof Short || val instanceof Byte)
                        ? val.toString() : Double.toString(d);
                return "<c r=\"" + ref + "\"><v>" + num + "</v></c>";
            }
        }
        return "<c r=\"" + ref + "\" t=\"inlineStr\"><is><t>" + xmlEscape(String.valueOf(val)) + "</t></is></c>";
    }

    private String sanitizeAndUniqueSheetName(String originalName, Set<String> usedNames) {
        if (originalName == null || originalName.isEmpty()) {
            originalName = "Sheet";
        }
        String sanitized = originalName.replaceAll("[\\\\/?*+\\[\\]:]", "_");
        
        if (sanitized.length() > 31) {
            sanitized = sanitized.substring(0, 31);
        }
        
        String finalName = sanitized;
        int counter = 1;
        while (usedNames.contains(finalName)) {
            String suffix = "_" + counter;
            int maxBaseLength = 31 - suffix.length();
            String base = sanitized.length() > maxBaseLength ? sanitized.substring(0, maxBaseLength) : sanitized;
            finalName = base + suffix;
            counter++;
        }
        usedNames.add(finalName);
        return finalName;
    }

    public static void msg(String message) {
        if (instance != null) {
            SwingUtilities.invokeLater(() -> {
                instance.msgSpaceAppender(message);
            });
        }
    }

    private void msgSpaceAppender(String message) {
        msgArea.append(message + "\n");
        msgArea.setCaretPosition(msgArea.getDocument().getLength());
    }
}