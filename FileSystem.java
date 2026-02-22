import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.filechooser.FileSystemView;
import javax.swing.table.*;

public class FileSystem extends JFrame {
    private final JTable table;
    private final DefaultTableModel tableModel;
    private JTextField pathField;
    private JTextField searchField;
    private JLabel statusLabel = null;
    private File currentDirectory;
    private boolean isDarkMode = false;
    private final JPanel topPanel;
    private final JPanel buttonPanel;
    private final JScrollPane tableScrollPane;
    private final JList<String> sidebarList;
    private final JScrollPane sidebarScroll;
    private JPopupMenu contextMenu;
    private final JProgressBar progressBar;

    public FileSystem() {
        setTitle("File Manager");
        setSize(1200, 650);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        // Sidebar
        String[] sidebarItems = {"Home", "Desktop", "Downloads", "Documents", "Pictures", "Music", "Videos"};
        sidebarList = new JList<>(sidebarItems);
        sidebarList.setFixedCellWidth(160);
        sidebarList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        sidebarList.setSelectedIndex(2);
        sidebarList.setCellRenderer(new IconListRenderer());
        sidebarList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                String selected = sidebarList.getSelectedValue();
                currentDirectory = getDirectory(selected);
                pathField.setText(currentDirectory.getAbsolutePath());
                loadFiles(currentDirectory);
            }
        });

        sidebarScroll = new JScrollPane(sidebarList);
        add(sidebarScroll, BorderLayout.WEST);

        // Top Panel with buttons
        topPanel = new JPanel(new BorderLayout(5, 5));
        buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));

        JButton createFileBtn = new JButton("Create File");
        JButton createFolderBtn = new JButton("Create Folder");
        JButton deleteBtn = new JButton("Delete");
        JButton refreshBtn = new JButton("Refresh");

        JToggleButton darkModeToggle = new JToggleButton("Dark Mode: Off");
        darkModeToggle.addActionListener(e -> {
            isDarkMode = !isDarkMode;
            darkModeToggle.setText(isDarkMode ? "Dark Mode: On" : "Dark Mode: Off");
            applyTheme();
        });

        createFileBtn.addActionListener(e -> createFileDialog());
        createFolderBtn.addActionListener(e -> createFolderDialog());
        deleteBtn.addActionListener(e -> deleteSelectedFile());
        refreshBtn.addActionListener(e -> {
            searchField.setText("Search 🔍");
            searchField.setForeground(Color.GRAY);
            loadFiles(currentDirectory);
        });

        buttonPanel.add(createFileBtn);
        buttonPanel.add(createFolderBtn);
        buttonPanel.add(deleteBtn);
        buttonPanel.add(refreshBtn);
        buttonPanel.add(darkModeToggle);

        // Path & Search panel
        JPanel pathSearchPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 5, 0, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0;
        gbc.weightx = 0.65;
        pathField = new JTextField();
        pathSearchPanel.add(pathField, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.35;
        searchField = new JTextField("Search 🔍");
        searchField.setForeground(Color.GRAY);
        pathSearchPanel.add(searchField, gbc);

        searchField.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                if (searchField.getText().equals("Search 🔍")) {
                    searchField.setText("");
                    searchField.setForeground(Color.BLACK);
                }
            }

            @Override
            public void focusLost(FocusEvent e) {
                if (searchField.getText().isEmpty()) {
                    searchField.setText("Search 🔍");
                    searchField.setForeground(Color.GRAY);
                }
            }
        });

        pathField.addActionListener(e -> {
            File dir = new File(pathField.getText());
            if (dir.isDirectory()) {
                currentDirectory = dir;
                loadFiles(currentDirectory);
            } else {
                statusLabel.setText("Invalid directory path.");
            }
        });

        searchField.addActionListener(e -> {
            String keyword = searchField.getText();
            if (!keyword.equals("Search 🔍")) {
                filterFiles(keyword);
            }
        });

        topPanel.add(buttonPanel, BorderLayout.WEST);
        topPanel.add(pathSearchPanel, BorderLayout.CENTER);
        add(topPanel, BorderLayout.NORTH);

        // Table
        String[] columns = {"Name", "Date Modified", "Type", "Size"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        table = new JTable(tableModel);
        table.setRowHeight(24);
        table.getColumnModel().getColumn(0).setCellRenderer(new FileIconRenderer());
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.getSelectedRow() != -1) {
                    String name = (String) tableModel.getValueAt(table.getSelectedRow(), 0);
                    File selected = new File(currentDirectory, name);
                    if (selected.isDirectory()) {
                        currentDirectory = selected;
                        pathField.setText(currentDirectory.getAbsolutePath());
                        loadFiles(currentDirectory);
                    } else {
                        openFile(selected);
                    }
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                int row = table.rowAtPoint(e.getPoint());
                if (row >= 0 && row < table.getRowCount()) {
                    table.getSelectionModel().setSelectionInterval(row, row);
                }
            }
        });

        table.setComponentPopupMenu(createContextMenu());
        tableScrollPane = new JScrollPane(table);
        add(tableScrollPane, BorderLayout.CENTER);

        // Bottom Status Panel
        JPanel bottomPanel = new JPanel(new BorderLayout());
        statusLabel = new JLabel("Status: Ready");
        progressBar = new JProgressBar();
        progressBar.setStringPainted(true);
        progressBar.setVisible(false);
        bottomPanel.add(statusLabel, BorderLayout.WEST);
        bottomPanel.add(progressBar, BorderLayout.EAST);
        add(bottomPanel, BorderLayout.SOUTH);

        // Load default dir
        currentDirectory = getDirectory("Downloads");
        pathField.setText(currentDirectory.getAbsolutePath());
        loadFiles(currentDirectory);
        applyTheme();
        setVisible(true);
    }

    private void applyTheme() {
        Color darkMatchaGreen = new Color(45, 55, 45); // Dark matcha green
        Color lightMatchaGreen = new Color(200, 230, 200); // Light matcha green
        Color textColor = Color.WHITE; // Text color for dark mode
        Color lightTextColor = Color.BLACK; // Text color for light mode
        Color matchaHighlight = new Color(142, 192, 144); // Matcha green highlight for selection (lighter green)

        Color bg = isDarkMode ? darkMatchaGreen : lightMatchaGreen;
        Color fg = isDarkMode ? textColor : lightTextColor;
        Color selectionBg = isDarkMode ? matchaHighlight.darker() : matchaHighlight;

        table.setBackground(bg);
        table.setForeground(fg);
        table.setSelectionBackground(selectionBg); // Matcha green highlight color
        table.setSelectionForeground(Color.WHITE); // Always white text on selection

        pathField.setBackground(bg);
        pathField.setForeground(fg);

        searchField.setBackground(bg);
        if (searchField.getText().equals("Search 🔍")) {
            searchField.setForeground(Color.GRAY);
        } else {
            searchField.setForeground(fg);
        }

        sidebarList.setBackground(bg);
        sidebarList.setForeground(fg);

        buttonPanel.setBackground(bg);
        topPanel.setBackground(bg);

        statusLabel.setForeground(fg);

        progressBar.setBackground(bg);
        progressBar.setForeground(fg);

        getContentPane().setBackground(bg); // Set the entire frame background

        SwingUtilities.updateComponentTreeUI(this);
    }

    private File getDirectory(String name) {
        String base = System.getProperty("user.home");
        return switch (name) {
            case "Desktop" -> new File(base, "Desktop");
            case "Downloads" -> new File(base, "Downloads");
            case "Documents" -> new File(base, "Documents");
            case "Pictures" -> new File(base, "Pictures");
            case "Music" -> new File(base, "Music");
            case "Videos" -> new File(base, "Videos");
            default -> new File(base);
        };
    }

    private void loadFiles(File dir) {
        SwingUtilities.invokeLater(() -> {
            tableModel.setRowCount(0);
            File[] files = dir.listFiles();
            if (files != null) {
                Arrays.sort(files, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
                for (File file : files) {
                    String name = file.getName();
                    String date = new SimpleDateFormat("dd/MM/yyyy hh:mm a").format(new Date(file.lastModified()));
                    String type = file.isDirectory() ? "Folder" : getFileExtension(file);
                    String size = file.isDirectory() ? "" : readableFileSize(file.length());
                    tableModel.addRow(new Object[]{name, date, type, size});
                }
            }
            statusLabel.setText("Loaded: " + dir.getAbsolutePath());
        });
    }

    private void filterFiles(String keyword) {
        if (keyword.isEmpty()) {
            loadFiles(currentDirectory);
            return;
        }
        String lowerKeyword = keyword.toLowerCase();
        SwingUtilities.invokeLater(() -> {
            tableModel.setRowCount(0);
            File[] files = currentDirectory.listFiles();
            if (files != null) {
                Arrays.sort(files, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
                for (File file : files) {
                    if (file.getName().toLowerCase().contains(lowerKeyword)) {
                        String name = file.getName();
                        String date = new SimpleDateFormat("dd/MM/yyyy hh:mm a").format(new Date(file.lastModified()));
                        String type = file.isDirectory() ? "Folder" : getFileExtension(file);
                        String size = file.isDirectory() ? "" : readableFileSize(file.length());
                        tableModel.addRow(new Object[]{name, date, type, size});
                    }
                }
            }
            statusLabel.setText("Search results for: " + keyword);
        });
    }

    private void createFileDialog() {
        JTextField nameField = new JTextField(15);
        String[] types = {".txt", ".docx", ".pdf", ".html", ".png", ".jpg"};
        JComboBox<String> typeBox = new JComboBox<>(types);

        JPanel panel = new JPanel();
        panel.add(new JLabel("File Name:"));
        panel.add(nameField);
        panel.add(new JLabel("Type:"));
        panel.add(typeBox);

        int result = JOptionPane.showConfirmDialog(this, panel, "Create New File",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);

        if (result == JOptionPane.OK_OPTION) {
            String fileName = nameField.getText().trim();
            if (fileName.isEmpty()) {
                JOptionPane.showMessageDialog(this, "File name cannot be empty.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            if (!fileName.contains(".")) fileName += typeBox.getSelectedItem();

            File newFile = new File(currentDirectory, fileName);
            try {
                if (newFile.exists()) {
                    JOptionPane.showMessageDialog(this, "File already exists.", "Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }
                boolean created = newFile.createNewFile();
                if (created) {
                    loadFiles(currentDirectory);
                    statusLabel.setText("File created: " + newFile.getName());
                } else {
                    JOptionPane.showMessageDialog(this, "Failed to create file.", "Error", JOptionPane.ERROR_MESSAGE);
                }
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Error creating file: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void createFolderDialog() {
        String folderName = JOptionPane.showInputDialog(this, "Enter folder name:", "Create New Folder", JOptionPane.PLAIN_MESSAGE);
        if (folderName != null) {
            folderName = folderName.trim();
            if (folderName.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Folder name cannot be empty.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            File newFolder = new File(currentDirectory, folderName);
            if (newFolder.exists()) {
                JOptionPane.showMessageDialog(this, "Folder already exists.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            boolean created = newFolder.mkdir();
            if (created) {
                loadFiles(currentDirectory);
                statusLabel.setText("Folder created: " + folderName);
            } else {
                JOptionPane.showMessageDialog(this, "Failed to create folder.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void deleteSelectedFile() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "No file selected.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        String fileName = (String) tableModel.getValueAt(selectedRow, 0);
        File target = new File(currentDirectory, fileName);

        int confirm = JOptionPane.showConfirmDialog(this,
                "Are you sure you want to delete \"" + fileName + "\"?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION);

        if (confirm == JOptionPane.YES_OPTION) {
            if (target.isDirectory()) {
                deleteDirectoryWithProgress(target);
            } else {
                if (target.delete()) {
                    loadFiles(currentDirectory);
                    statusLabel.setText("Deleted file: " + fileName);
                } else {
                    JOptionPane.showMessageDialog(this, "Failed to delete file.", "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }
    }

    private void deleteDirectoryWithProgress(File dir) {
        SwingWorker<Void, Integer> worker = new SwingWorker<>() {
            @Override
            protected Void doInBackground() throws Exception {
                progressBar.setVisible(true);
                statusLabel.setText("Deleting folder: " + dir.getName());
                List<File> filesToDelete = new ArrayList<>();
                collectFiles(dir, filesToDelete);

                int total = filesToDelete.size();
                int count = 0;

                for (File file : filesToDelete) {
                    file.delete();
                    count++;
                    int progress = (int) ((count / (float) total) * 100);
                    setProgress(progress);
                }
                dir.delete();
                return null;
            }

            @Override
            protected void done() {
                progressBar.setVisible(false);
                loadFiles(currentDirectory);
                statusLabel.setText("Folder deleted: " + dir.getName());
            }
        };
        worker.addPropertyChangeListener(evt -> {
            if ("progress".equals(evt.getPropertyName())) {
                progressBar.setValue((Integer) evt.getNewValue());
            }
        });
        worker.execute();
    }

    private void collectFiles(File dir, List<File> fileList) {
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (f.isDirectory())
                    collectFiles(f, fileList);
                fileList.add(f);
            }
        }
    }

    private void openFile(File file) {
        try {
            Desktop.getDesktop().open(file);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Cannot open file: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private String getFileExtension(File file) {
        String name = file.getName();
        int lastDot = name.lastIndexOf(".");
        if (lastDot == -1) return "";
        return name.substring(lastDot + 1).toUpperCase() + " File";
    }

    private String readableFileSize(long size) {
        if (size <= 0) return "0 B";
        final String[] units = {"B", "KB", "MB", "GB", "TB"};
        int digitGroups = (int) (Math.log10(size) / Math.log10(1024));
        return String.format("%.1f %s", size / Math.pow(1024, digitGroups), units[digitGroups]);
    }

    private JPopupMenu createContextMenu() {
        contextMenu = new JPopupMenu();

        JMenuItem renameItem = new JMenuItem("Rename");
        JMenuItem moveItem = new JMenuItem("Move");
        JMenuItem metadataItem = new JMenuItem("View Metadata");

        renameItem.addActionListener(e -> renameFile());
        moveItem.addActionListener(e -> moveFile());
        metadataItem.addActionListener(e -> showMetadata());

        contextMenu.add(renameItem);
        contextMenu.add(moveItem);
        contextMenu.add(metadataItem);

        return contextMenu;
    }

    private void renameFile() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "No file selected.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        String oldName = (String) tableModel.getValueAt(selectedRow, 0);
        File oldFile = new File(currentDirectory, oldName);

        String newName = JOptionPane.showInputDialog(this, "Enter new name:", oldName);
        if (newName != null) {
            newName = newName.trim();
            if (newName.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Name cannot be empty.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            File newFile = new File(currentDirectory, newName);
            if (newFile.exists()) {
                JOptionPane.showMessageDialog(this, "A file with that name already exists.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            boolean success = oldFile.renameTo(newFile);
            if (success) {
                loadFiles(currentDirectory);
                statusLabel.setText("Renamed \"" + oldName + "\" to \"" + newName + "\"");
            } else {
                JOptionPane.showMessageDialog(this, "Rename failed.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void moveFile() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "No file selected.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        String fileName = (String) tableModel.getValueAt(selectedRow, 0);
        File sourceFile = new File(currentDirectory, fileName);

        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Select Destination Folder");

        int result = chooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File destDir = chooser.getSelectedFile();
            File destFile = new File(destDir, fileName);
            if (destFile.exists()) {
                JOptionPane.showMessageDialog(this, "File already exists in destination.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            try {
                Files.move(sourceFile.toPath(), destFile.toPath());
                loadFiles(currentDirectory);
                statusLabel.setText("Moved \"" + fileName + "\" to \"" + destDir.getAbsolutePath() + "\"");
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Move failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void showMetadata() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(this, "No file selected.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        String fileName = (String) tableModel.getValueAt(selectedRow, 0);
        File file = new File(currentDirectory, fileName);

        try {
            BasicFileAttributes attrs = Files.readAttributes(file.toPath(), BasicFileAttributes.class);
            StringBuilder meta = new StringBuilder();
            meta.append("File: ").append(file.getName()).append("\n");
            meta.append("Path: ").append(file.getAbsolutePath()).append("\n");
            meta.append("Size: ").append(readableFileSize(attrs.size())).append("\n");
            meta.append("Creation Time: ").append(attrs.creationTime()).append("\n");
            meta.append("Last Access Time: ").append(attrs.lastAccessTime()).append("\n");
            meta.append("Last Modified Time: ").append(attrs.lastModifiedTime()).append("\n");
            meta.append("Is Directory: ").append(attrs.isDirectory()).append("\n");
            meta.append("Is Symbolic Link: ").append(attrs.isSymbolicLink()).append("\n");

            JOptionPane.showMessageDialog(this, meta.toString(), "Metadata", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Failed to get metadata: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // Renderer for sidebar icons
    private class IconListRenderer extends DefaultListCellRenderer {
        private final FileSystemView fsv = FileSystemView.getFileSystemView();

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value,
                                                      int index, boolean isSelected, boolean cellHasFocus) {
            JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            File file = getDirectory(value.toString());
            Icon icon = fsv.getSystemIcon(file);
            label.setIcon(icon);
            return label;
        }
    }

    // Renderer for file icons in the table
    private class FileIconRenderer extends DefaultTableCellRenderer {
        private final FileSystemView fsv = FileSystemView.getFileSystemView();

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                                                       boolean isSelected, boolean hasFocus, int row, int column) {
            JLabel label = (JLabel) super.getTableCellRendererComponent(table, value,
                    isSelected, hasFocus, row, column);
            String filename = (String) value;
            File file = new File(currentDirectory, filename);
            Icon icon = fsv.getSystemIcon(file);
            label.setIcon(icon);
            // Always set text color white when selected, otherwise use default foreground
            if (isSelected) {
                label.setForeground(Color.WHITE);
            } else {
                label.setForeground(table.getForeground());
            }
            return label;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(FileSystem::new);
    }
}

