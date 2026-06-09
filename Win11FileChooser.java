package work06;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.TreePath;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;

public class Win11FileChooser extends JDialog {
    private File selectedFile = null;
    private File currentDir;
    private JTextField pathField;
    private DefaultTableModel tableModel;
    private JTable fileTable;
    private JTree folderTree;
    
    // Windows 11 风格颜色
    private static final Color PRIMARY_COLOR = new Color(0, 120, 215);
    private static final Color HOVER_COLOR = new Color(243, 243, 243);
    private static final Color SELECTED_COLOR = new Color(224, 224, 224);
    private static final Color BORDER_COLOR = new Color(220, 220, 220);
    private static final Color BG_COLOR = new Color(255, 255, 255);
    private static final Color PANEL_BG = new Color(250, 250, 250);
    
    public Win11FileChooser(Frame parent, String title, boolean loadMode) {
        super(parent, title, true);
        setSize(1000, 650);
        setLocationRelativeTo(parent);
        setLayout(new BorderLayout(0, 0));
        
        currentDir = new File(System.getProperty("user.dir"));
        
        initComponents(loadMode);
        loadFiles();
    }
    
    private void initComponents(boolean loadMode) {
        // 顶部工具栏
        JPanel topPanel = new JPanel(new BorderLayout(8, 0));
        topPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        topPanel.setBackground(BG_COLOR);
        
        // 导航按钮
        JPanel navButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        navButtons.setBackground(BG_COLOR);
        JButton backButton = createNavButton("←", "后退");
        JButton upButton = createNavButton("↑", "上级目录");
        JButton refreshButton = createNavButton("↻", "刷新");
        navButtons.add(backButton);
        navButtons.add(upButton);
        navButtons.add(refreshButton);
        
        // 路径输入框
        pathField = new JTextField(currentDir.getAbsolutePath());
        pathField.setFont(new Font("微软雅黑", Font.PLAIN, 13));
        pathField.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(BORDER_COLOR, 1),
            BorderFactory.createEmptyBorder(6, 10, 6, 10)
        ));
        pathField.setBackground(Color.WHITE);
        pathField.setForeground(new Color(50, 50, 50));
        
        topPanel.add(navButtons, BorderLayout.WEST);
        topPanel.add(pathField, BorderLayout.CENTER);
        
        // 中间分割面板
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        splitPane.setDividerLocation(200);
        splitPane.setResizeWeight(0.2);
        splitPane.setBorder(null);
        splitPane.setDividerSize(1);
        
        // 左侧文件夹树
        folderTree = createFolderTree();
        JScrollPane treeScroll = new JScrollPane(folderTree);
        treeScroll.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
        treeScroll.getViewport().setBackground(BG_COLOR);
        
        // 右侧文件列表
        String[] columns = {"名称", "修改日期", "类型", "大小"};
        tableModel = new DefaultTableModel(columns, 0) {
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        fileTable = new JTable(tableModel);
        fileTable.setFont(new Font("微软雅黑", Font.PLAIN, 13));
        fileTable.setRowHeight(30);
        fileTable.getTableHeader().setFont(new Font("微软雅黑", Font.BOLD, 12));
        fileTable.getTableHeader().setPreferredSize(new Dimension(0, 32));
        fileTable.getTableHeader().setBackground(PANEL_BG);
        fileTable.getTableHeader().setForeground(new Color(80, 80, 80));
        fileTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        fileTable.setGridColor(new Color(240, 240, 240));
        fileTable.setSelectionBackground(new Color(200, 220, 240));
        fileTable.setSelectionForeground(Color.BLACK);
        fileTable.setBackground(Color.WHITE);
        fileTable.setShowVerticalLines(false);
        fileTable.setShowHorizontalLines(true);
        
        JScrollPane tableScroll = new JScrollPane(fileTable);
        tableScroll.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
        tableScroll.getViewport().setBackground(BG_COLOR);
        
        splitPane.setLeftComponent(treeScroll);
        splitPane.setRightComponent(tableScroll);
        
        // 底部按钮
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        buttonPanel.setBackground(PANEL_BG);
        buttonPanel.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_COLOR));
        
        JButton selectButton = new JButton(loadMode ? "打开" : "保存");
        JButton cancelButton = new JButton("取消");
        
        styleButton(selectButton, PRIMARY_COLOR);
        styleButton(cancelButton, null);
        
        selectButton.setPreferredSize(new Dimension(90, 32));
        cancelButton.setPreferredSize(new Dimension(90, 32));
        
        buttonPanel.add(selectButton);
        buttonPanel.add(cancelButton);
        
        // 添加到主面板
        add(topPanel, BorderLayout.NORTH);
        add(splitPane, BorderLayout.CENTER);
        add(buttonPanel, BorderLayout.SOUTH);
        
        // 事件监听
        setupEventListeners(loadMode, selectButton, cancelButton, backButton, upButton, refreshButton);
    }
    
    private JButton createNavButton(String text, String tooltip) {
        JButton button = new JButton(text);
        button.setFont(new Font("Segoe UI Symbol", Font.PLAIN, 16));
        button.setPreferredSize(new Dimension(40, 32));
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setCursor(new Cursor(Cursor.HAND_CURSOR));
        button.setToolTipText(tooltip);
        button.setForeground(new Color(60, 60, 60));
        
        button.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) {
                button.setBackground(HOVER_COLOR);
                button.setOpaque(true);
            }
            public void mouseExited(MouseEvent e) {
                button.setOpaque(false);
            }
            public void mousePressed(MouseEvent e) {
                button.setBackground(SELECTED_COLOR);
            }
            public void mouseReleased(MouseEvent e) {
                button.setBackground(HOVER_COLOR);
            }
        });
        
        return button;
    }
    
    private void styleButton(JButton button, Color bgColor) {
        button.setFont(new Font("微软雅黑", Font.PLAIN, 13));
        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setCursor(new Cursor(Cursor.HAND_CURSOR));
        
        if (bgColor != null) {
            button.setBackground(bgColor);
            button.setForeground(Color.WHITE);
        } else {
            button.setBackground(new Color(240, 240, 240));
            button.setForeground(new Color(50, 50, 50));
        }
        
        button.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) {
                if (bgColor != null) {
                    button.setBackground(bgColor.darker());
                } else {
                    button.setBackground(new Color(230, 230, 230));
                }
            }
            public void mouseExited(MouseEvent e) {
                if (bgColor != null) {
                    button.setBackground(bgColor);
                } else {
                    button.setBackground(new Color(240, 240, 240));
                }
            }
            public void mousePressed(MouseEvent e) {
                if (bgColor != null) {
                    button.setBackground(bgColor.darker().darker());
                } else {
                    button.setBackground(new Color(220, 220, 220));
                }
            }
            public void mouseReleased(MouseEvent e) {
                if (bgColor != null) {
                    button.setBackground(bgColor.darker());
                } else {
                    button.setBackground(new Color(230, 230, 230));
                }
            }
        });
    }
    
    private JTree createFolderTree() {
        DefaultMutableTreeNode root = new DefaultMutableTreeNode("此电脑");
        
        // 添加磁盘根目录
        File[] roots = File.listRoots();
        for (File r : roots) {
            DefaultMutableTreeNode node = new DefaultMutableTreeNode(r);
            root.add(node);
        }
        
        // 添加常用文件夹
        String userHome = System.getProperty("user.home");
        addQuickAccessNode(root, new File(userHome + "/Desktop"), "🖥 桌面");
        addQuickAccessNode(root, new File(userHome + "/Downloads"), "⬇ 下载");
        addQuickAccessNode(root, new File(userHome + "/Documents"), "📄 文档");
        addQuickAccessNode(root, new File(userHome + "/Pictures"), "🖼 图片");
        addQuickAccessNode(root, new File(userHome + "/Music"), "🎵 音乐");
        addQuickAccessNode(root, new File(userHome + "/Videos"), "🎬 视频");
        
        JTree tree = new JTree(root);
        tree.setFont(new Font("微软雅黑", Font.PLAIN, 13));
        tree.setRowHeight(28);
        tree.setRootVisible(true);
        tree.setShowsRootHandles(true);
        tree.setBackground(BG_COLOR);
        tree.setForeground(new Color(50, 50, 50));
        
        // 自定义渲染器
        tree.setCellRenderer(new DefaultTreeCellRenderer() {
            public Component getTreeCellRendererComponent(JTree tree, Object value,
                    boolean sel, boolean expanded, boolean leaf, int row, boolean hasFocus) {
                super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, row, hasFocus);
                setBackgroundNonSelectionColor(BG_COLOR);
                setBackgroundSelectionColor(SELECTED_COLOR);
                setTextSelectionColor(Color.BLACK);
                setTextNonSelectionColor(new Color(50, 50, 50));
                return this;
            }
        });

        return tree;
    }
    
    private void addQuickAccessNode(DefaultMutableTreeNode parent, File folder, String name) {
        if (folder.exists()) {
            DefaultMutableTreeNode node = new DefaultMutableTreeNode(folder) {
                public String toString() {
                    return name;
                }
            };
            parent.add(node);
        }
    }
    
    private void setupEventListeners(boolean loadMode, JButton selectButton, 
                                     JButton cancelButton, JButton backButton,
                                     JButton upButton, JButton refreshButton) {
        // 路径框回车
        pathField.addActionListener(e -> navigateToPath());
        
        // 后退按钮
        backButton.addActionListener(e -> {
            File parent = currentDir.getParentFile();
            if (parent != null) {
                navigateTo(parent);
            }
        });
        
        // 上级目录按钮
        upButton.addActionListener(e -> {
            File parent = currentDir.getParentFile();
            if (parent != null) {
                navigateTo(parent);
            }
        });
        
        // 刷新按钮
        refreshButton.addActionListener(e -> loadFiles());
        
        // 文件夹树选择
        folderTree.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 1) {
                    TreePath path = folderTree.getPathForLocation(e.getX(), e.getY());
                    if (path != null) {
                        DefaultMutableTreeNode node = (DefaultMutableTreeNode) path.getLastPathComponent();
                        Object userObj = node.getUserObject();
                        if (userObj instanceof File) {
                            File dir = (File) userObj;
                            if (dir.isDirectory()) {
                                navigateTo(dir);
                            }
                        }
                    }
                }
            }
        });
        
        // 文件列表双击
        fileTable.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    handleFileSelection(loadMode, selectButton);
                }
            }
        });
        
        // 选择按钮
        selectButton.addActionListener(e -> {
            if (handleFileSelection(loadMode, selectButton)) {
                dispose();
            }
        });
        
        // 取消按钮
        cancelButton.addActionListener(e -> {
            selectedFile = null;
            dispose();
        });
    }
    
    private void navigateToPath() {
        File newDir = new File(pathField.getText());
        if (newDir.exists() && newDir.isDirectory()) {
            navigateTo(newDir);
        } else {
            JOptionPane.showMessageDialog(this, "路径不存在或不是文件夹！", "错误", JOptionPane.ERROR_MESSAGE);
        }
    }
    
    private void navigateTo(File dir) {
        currentDir = dir;
        pathField.setText(dir.getAbsolutePath());
        loadFiles();
    }
    
    private void loadFiles() {
        tableModel.setRowCount(0);
        
        if (!currentDir.exists() || !currentDir.isDirectory()) {
            return;
        }
        
        File[] files = currentDir.listFiles();
        if (files == null) return;
        
        // 排序：文件夹在前，文件在后
        java.util.Arrays.sort(files, (a, b) -> {
            if (a.isDirectory() && !b.isDirectory()) return -1;
            if (!a.isDirectory() && b.isDirectory()) return 1;
            return a.getName().compareToIgnoreCase(b.getName());
        });
        
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        
        for (File f : files) {
            String name = f.getName();
            String modified = sdf.format(new Date(f.lastModified()));
            String type = f.isDirectory() ? "📁 文件夹" : getFileType(name);
            String size = f.isDirectory() ? "-" : formatFileSize(f.length());
            
            tableModel.addRow(new Object[]{name, modified, type, size});
        }
    }
    
    private boolean handleFileSelection(boolean loadMode, JButton selectButton) {
        int row = fileTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "请先选择一个文件！", "提示", JOptionPane.WARNING_MESSAGE);
            return false;
        }
        
        String fileName = (String) tableModel.getValueAt(row, 0);
        File file = new File(currentDir, fileName);
        
        if (file.isDirectory()) {
            navigateTo(file);
            return false;
        }
        
        if (loadMode || !fileName.isEmpty()) {
            selectedFile = file;
            dispose();
            return true;
        }
        
        return false;
    }
    
    private String getFileType(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex > 0) {
            String ext = fileName.substring(dotIndex + 1).toLowerCase();
            switch (ext) {
                case "txt": return "📝 文本文档";
                case "doc": return "📘 Word 97-2003 文档";
                case "docx": return "📘 Word 文档";
                case "xls": return "📗 Excel 97-2003 工作表";
                case "xlsx": return "📗 Excel 工作表";
                case "ppt": return "📙 PowerPoint 97-2003 演示文稿";
                case "pptx": return "📙 PowerPoint 演示文稿";
                case "pdf": return "📕 PDF 文档";
                case "jpg":
                case "jpeg": return "🖼 JPEG 图像";
                case "png": return "🖼 PNG 图像";
                case "gif": return "🖼 GIF 图像";
                case "bmp": return "🖼 BMP 图像";
                case "zip": return "📦 ZIP 压缩文件";
                case "rar": return "📦 RAR 压缩文件";
                case "7z": return "📦 7-Zip 压缩文件";
                case "mp3": return "🎵 MP3 音频";
                case "wav": return "🎵 WAV 音频";
                case "mp4": return "🎬 MP4 视频";
                case "avi": return "🎬 AVI 视频";
                case "mkv": return "🎬 MKV 视频";
                case "exe": return "⚙ 应用程序";
                case "java": return "☕ Java 源文件";
                case "class": return "☕ Java 类文件";
                case "py": return "🐍 Python 源文件";
                case "js": return "⚡ JavaScript 文件";
                case "html":
                case "htm": return "🌐 HTML 文档";
                case "css": return "🎨 CSS 样式表";
                default: return ext.toUpperCase() + " 文件";
            }
        }
        return "📄 文件";
    }
    
    private String formatFileSize(long size) {
        if (size < 1024) {
            return size + " B";
        } else if (size < 1024 * 1024) {
            return String.format("%.2f KB", size / 1024.0);
        } else if (size < 1024 * 1024 * 1024) {
            return String.format("%.2f MB", size / (1024.0 * 1024));
        } else {
            return String.format("%.2f GB", size / (1024.0 * 1024 * 1024));
        }
    }
    
    public File getSelectedFile() {
        return selectedFile;
    }
}
