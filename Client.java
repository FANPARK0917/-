package work06;

import java.io.*;
import java.net.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

/**
 * 客户端主类 - GUI版本，实现聊天室客户端功能
 */
public class Client extends JFrame {
    private Socket socket;
    private InputStream in;
    private OutputStream out;
    private String username;
    private volatile boolean running = true;
    
    private JTextArea chatArea;
    private JTextField inputField;
    private JTextField ipField;
    private JTextField portField;
    private JTextField usernameField;
    private JButton connectButton;
    private JButton sendButton;
    private JButton fileButton;
    private JLabel statusLabel;
    private Thread receiveThread;
    
    private DefaultListModel<String> onlineUserListModel;
    private JList<String> onlineUserList;
    private JLabel onlineCountLabel;

    public Client() {
        initGUI();
    }

    /**
     * 初始化GUI界面
     */
    private void initGUI() {
        setTitle("聊天室客户端");
        setSize(900, 650);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // 顶部：连接面板
        JPanel connectPanel = new JPanel(new GridLayout(2, 4, 5, 5));
        connectPanel.setBorder(BorderFactory.createTitledBorder("连接设置"));
        
        ipField = new JTextField("192.168.31.201");
        portField = new JTextField("8888");
        usernameField = new JTextField();
        connectButton = new JButton("连接");
        statusLabel = new JLabel("未连接");
        statusLabel.setForeground(Color.RED);
        
        connectPanel.add(new JLabel("服务器IP:"));
        connectPanel.add(ipField);
        connectPanel.add(new JLabel("端口:"));
        connectPanel.add(portField);
        connectPanel.add(new JLabel("用户名:"));
        connectPanel.add(usernameField);
        
        JPanel statusPanel = new JPanel(new BorderLayout());
        statusPanel.add(connectButton, BorderLayout.EAST);
        statusPanel.add(statusLabel, BorderLayout.CENTER);
        connectPanel.add(statusPanel);

        // 中间：左侧在线用户列表，右侧聊天区域
        JPanel centerPanel = new JPanel(new BorderLayout(10, 0));
        
        // 在线用户列表面板
        onlineUserListModel = new DefaultListModel<>();
        onlineUserList = new JList<>(onlineUserListModel);
        onlineUserList.setFont(new Font("微软雅黑", Font.PLAIN, 12));
        JScrollPane userScrollPane = new JScrollPane(onlineUserList);
        userScrollPane.setPreferredSize(new Dimension(150, 0));
        userScrollPane.setBorder(BorderFactory.createTitledBorder("在线用户"));
        
        // 在线人数标签
        JPanel userListPanel = new JPanel(new BorderLayout());
        userListPanel.add(userScrollPane, BorderLayout.CENTER);
        onlineCountLabel = new JLabel("在线人数: 0");
        onlineCountLabel.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
        userListPanel.add(onlineCountLabel, BorderLayout.SOUTH);
        
        // 聊天显示区域
        chatArea = new JTextArea();
        chatArea.setEditable(false);
        chatArea.setFont(new Font("微软雅黑", Font.PLAIN, 13));
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        JScrollPane chatScrollPane = new JScrollPane(chatArea);
        chatScrollPane.setBorder(BorderFactory.createTitledBorder("聊天记录"));
        
        centerPanel.add(userListPanel, BorderLayout.WEST);
        centerPanel.add(chatScrollPane, BorderLayout.CENTER);

        // 底部：输入和发送区域
        JPanel inputPanel = new JPanel(new BorderLayout(5, 5));
        inputPanel.setBorder(BorderFactory.createTitledBorder("发送消息"));
        
        inputField = new JTextField();
        inputField.setEnabled(false);
        sendButton = new JButton("发送");
        sendButton.setEnabled(false);
        fileButton = new JButton("发送文件");
        fileButton.setEnabled(false);
        
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonPanel.add(fileButton);
        buttonPanel.add(sendButton);
        
        inputPanel.add(inputField, BorderLayout.CENTER);
        inputPanel.add(buttonPanel, BorderLayout.EAST);

        mainPanel.add(connectPanel, BorderLayout.NORTH);
        mainPanel.add(centerPanel, BorderLayout.CENTER);
        mainPanel.add(inputPanel, BorderLayout.SOUTH);

        add(mainPanel);

        // 事件监听
        connectButton.addActionListener(e -> connectToServer());
        sendButton.addActionListener(e -> sendMessage());
        fileButton.addActionListener(e -> sendFileWithDialog());
        inputField.addActionListener(e -> sendMessage());
        
        // 为在线用户列表添加右键菜单
        setupUserListContextMenu();
        
        // 窗口关闭事件
        addWindowListener(new WindowAdapter() {
            public void windowClosing(WindowEvent e) {
                disconnect();
            }
        });
    }

    /**
     * 设置在线用户列表的右键菜单
     */
    private void setupUserListContextMenu() {
        JPopupMenu popupMenu = new JPopupMenu();
        
        JMenuItem sendPrivateMessageItem = new JMenuItem("发送私聊消息");
        JMenuItem sendPrivateFileItem = new JMenuItem("发送私聊文件");
        
        sendPrivateMessageItem.addActionListener(e -> {
            String selectedUser = onlineUserList.getSelectedValue();
            if (selectedUser != null) {
                inputField.setText("@" + selectedUser + " ");
                inputField.requestFocus();
            } else {
                JOptionPane.showMessageDialog(this, "请先选择一个用户！", "提示", JOptionPane.WARNING_MESSAGE);
            }
        });
        
        sendPrivateFileItem.addActionListener(e -> {
            String selectedUser = onlineUserList.getSelectedValue();
            if (selectedUser != null) {
                sendPrivateFileToUser(selectedUser);
            } else {
                JOptionPane.showMessageDialog(this, "请先选择一个用户！", "提示", JOptionPane.WARNING_MESSAGE);
            }
        });
        
        popupMenu.add(sendPrivateMessageItem);
        popupMenu.add(sendPrivateFileItem);
        
        onlineUserList.setComponentPopupMenu(popupMenu);
        
        // 双击用户也可以发送私聊消息
        onlineUserList.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    String selectedUser = onlineUserList.getSelectedValue();
                    if (selectedUser != null) {
                        inputField.setText("@" + selectedUser + " ");
                        inputField.requestFocus();
                    }
                }
            }
        });
    }

    /**
     * 更新在线用户列表
     */
    private void updateOnlineUsers(java.util.List<String> users) {
        SwingUtilities.invokeLater(() -> {
            onlineUserListModel.clear();
            for (String user : users) {
                onlineUserListModel.addElement(user);
            }
            onlineCountLabel.setText("在线人数: " + users.size());
        });
    }

    /**
     * 连接服务器
     */
    private void connectToServer() {
        String ip = ipField.getText().trim();
        String portStr = portField.getText().trim();
        username = usernameField.getText().trim();
        
        if (ip.isEmpty() || portStr.isEmpty() || username.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请填写完整的连接信息！", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        int port;
        try {
            port = Integer.parseInt(portStr);
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "端口号格式错误！", "错误", JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        connectButton.setEnabled(false);
        statusLabel.setText("连接中...");
        statusLabel.setForeground(Color.ORANGE);
        
        Thread connectThread = new Thread(() -> {
            try {
                socket = new Socket(ip, port);
                in = socket.getInputStream();
                out = socket.getOutputStream();
                
                // 启动接收线程
                receiveThread = new Thread(new ReceiveTask());
                receiveThread.setDaemon(true);
                receiveThread.start();
                
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("已连接");
                    statusLabel.setForeground(Color.GREEN);
                    inputField.setEnabled(true);
                    sendButton.setEnabled(true);
                    fileButton.setEnabled(true);
                    ipField.setEnabled(false);
                    portField.setEnabled(false);
                    usernameField.setEnabled(false);
                    appendMessage("[系统] 正在等待服务器验证...\n");
                });
                
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("连接失败");
                    statusLabel.setForeground(Color.RED);
                    connectButton.setEnabled(true);
                    JOptionPane.showMessageDialog(this, "连接服务器失败：" + e.getMessage(), "错误", JOptionPane.ERROR_MESSAGE);
                });
            }
        });
        connectThread.setDaemon(true);
        connectThread.start();
    }

    /**
     * 断开连接
     */
    private void disconnect() {
        running = false;
        try {
            if (out != null) {
                out.write(intToBytes(3));
                out.flush();
            }
        } catch (IOException e) {}
        
        close();
        
        if (receiveThread != null) {
            try {
                receiveThread.join(2000);
            } catch (InterruptedException e) {}
        }
    }

    /**
     * 发送消息
     */
    private void sendMessage() {
        String message = inputField.getText().trim();
        if (message.isEmpty()) return;
        
        if (message.startsWith("@")) {
            sendPrivateMessage(message);
        } else {
            sendTextMessage("all", message);
        }
        
        inputField.setText("");
    }

    /**
     * 发送私聊消息
     */
    private void sendPrivateMessage(String input) {
        int spaceIdx = input.indexOf(' ');
        if (spaceIdx == -1) {
            appendMessage("[系统] 私聊格式错误，正确格式：@用户名 消息内容\n");
            return;
        }
        String target = input.substring(1, spaceIdx);
        String content = input.substring(spaceIdx + 1);
        sendTextMessage(target, content);
    }

    /**
     * 发送文本消息
     */
    private void sendTextMessage(String target, String content) {
        try {
            out.write(intToBytes(1));
            writeString(target);
            writeString(content);
            out.flush();
        } catch (IOException e) {
            appendMessage("[系统] 发送消息失败\n");
            running = false;
        }
    }

    /**
     * 写入字符串（带长度前缀）
     */
    private void writeString(String str) throws IOException {
        byte[] bytes = str.getBytes("UTF-8");
        out.write(intToBytes(bytes.length));
        out.write(bytes);
    }

    /**
     * 发送文件（通过对话框选择群发或私发）
     */
    private void sendFileWithDialog() {
        File file = browseFile();
        
        if (file == null) {
            return;
        }
        
        if (!file.exists() || !file.isFile()) {
            JOptionPane.showMessageDialog(this, "文件不存在或不是有效文件！", "错误", JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        if (file.length() > 50 * 1024 * 1024) {
            JOptionPane.showMessageDialog(this, "文件过大（超过50MB），无法发送", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        // 询问是群发还是私发
        String[] sendOptions = {"群发", "私发"};
        int sendChoice = JOptionPane.showOptionDialog(this, 
            "请选择发送方式：", "发送文件", 
            JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, 
            null, sendOptions, sendOptions[0]);
        
        if (sendChoice == 0) {
            // 群发
            sendFile(file, "all");
        } else if (sendChoice == 1) {
            // 私发 - 弹出用户选择对话框
            showUserSelectionDialog(file);
        }
    }

    /**
     * 通过文件浏览器选择文件
     */
    private File browseFile() {
        Win11FileChooser chooser = new Win11FileChooser(this, "选择要发送的文件", true);
        chooser.setVisible(true);
        return chooser.getSelectedFile();
    }

    /**
     * 显示用户选择对话框用于私发文件
     */
    private void showUserSelectionDialog(File file) {
        if (onlineUserListModel.getSize() == 0) {
            JOptionPane.showMessageDialog(this, "当前没有在线用户！", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        String[] users = new String[onlineUserListModel.getSize()];
        for (int i = 0; i < users.length; i++) {
            users[i] = onlineUserListModel.getElementAt(i);
        }
        
        String selectedUser = (String) JOptionPane.showInputDialog(this,
            "选择要发送的用户：", "私发文件",
            JOptionPane.QUESTION_MESSAGE, null, users, users[0]);
        
        if (selectedUser != null) {
            sendFile(file, selectedUser);
        }
    }

    /**
     * 发送私聊文件给指定用户（从右键菜单调用）
     */
    private void sendPrivateFileToUser(String targetUser) {
        File file = browseFile();
        
        if (file == null) {
            return;
        }
        
        if (!file.exists() || !file.isFile()) {
            JOptionPane.showMessageDialog(this, "文件不存在或不是有效文件！", "错误", JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        if (file.length() > 50 * 1024 * 1024) {
            JOptionPane.showMessageDialog(this, "文件过大（超过50MB），无法发送", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        sendFile(file, targetUser);
    }

    /**
     * 发送文件
     */
    private void sendFile(File file, String target) {
        final File finalFile = file;
        final String finalTarget = target;
        
        Thread sendThread = new Thread(() -> {
            byte[] fileData;
            try (FileInputStream fis = new FileInputStream(finalFile)) {
                fileData = new byte[(int) finalFile.length()];
                int bytesRead = 0;
                while (bytesRead < fileData.length) {
                    int read = fis.read(fileData, bytesRead, fileData.length - bytesRead);
                    if (read == -1) break;
                    bytesRead += read;
                }
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> 
                    appendMessage("[系统] 读取文件失败：" + e.getMessage() + "\n")
                );
                return;
            }

            try {
                out.write(intToBytes(2));
                byte[] targetBytes = finalTarget.getBytes("UTF-8");
                out.write(intToBytes(targetBytes.length));
                out.write(targetBytes);
                
                String fileName = finalFile.getName();
                byte[] nameBytes = fileName.getBytes("UTF-8");
                out.write(intToBytes(nameBytes.length));
                out.write(nameBytes);
                
                out.write(longToBytes(finalFile.length()));
                out.write(fileData);
                out.flush();
                SwingUtilities.invokeLater(() -> 
                    appendMessage("[系统] 文件发送中...\n")
                );
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> 
                    appendMessage("[系统] 发送文件失败：" + e.getMessage() + "\n")
                );
            }
        });
        sendThread.setDaemon(true);
        sendThread.start();
    }

    /**
     * 添加消息到聊天区域
     */
    private void appendMessage(String message) {
        SwingUtilities.invokeLater(() -> {
            chatArea.append(message);
            chatArea.setCaretPosition(chatArea.getDocument().getLength());
        });
    }

    /**
     * 读取4字节整数（大端序）
     */
    private int readInt() throws IOException {
        byte[] b = new byte[4];
        int read = 0;
        while (read < 4) {
            int n = in.read(b, read, 4 - read);
            if (n == -1) return -1;
            read += n;
        }
        return ((b[0] & 0xFF) << 24) | ((b[1] & 0xFF) << 16) | 
               ((b[2] & 0xFF) << 8) | (b[3] & 0xFF);
    }

    /**
     * 读取字符串（先读长度，再读内容）
     */
    private String readString() throws IOException {
        int len = readInt();
        if (len <= 0) return "";
        return new String(readBytes(len), "UTF-8");
    }

    /**
     * 读取指定长度的字节数组
     */
    private byte[] readBytes(int len) throws IOException {
        byte[] data = new byte[len];
        int read = 0;
        while (read < len) {
            int n = in.read(data, read, len - read);
            if (n == -1) throw new IOException("读取失败");
            read += n;
        }
        return data;
    }

    /**
     * 解析在线用户列表消息
     */
    private void parseUserListMessage(String message) {
        if (message.startsWith("[在线用户]")) {
            String userListStr = message.substring("[在线用户]".length()).trim();
            java.util.List<String> users = new java.util.ArrayList<>();
            if (!userListStr.isEmpty()) {
                String[] userArray = userListStr.split(",");
                for (int i = 0; i < userArray.length; i++) {
                    String trimmedUser = userArray[i].trim();
                    if (!trimmedUser.isEmpty()) {
                        users.add(trimmedUser);
                    }
                }
            }
            updateOnlineUsers(users);
        }
    }

    /**
     * 接收任务内部类 - 在后台线程中持续接收服务器消息
     */
    class ReceiveTask implements Runnable {
        public void run() {
            try {
                // 首先接收登录提示
                int promptType = readInt();
                if (promptType == 1) {
                    String prompt = readString();
                    appendMessage(prompt + "\n");
                }
                
                // 自动发送用户名（已在连接时输入）
                byte[] usernameBytes = username.getBytes("UTF-8");
                out.write(intToBytes(usernameBytes.length));
                out.write(usernameBytes);
                out.flush();

                // 接收登录结果
                int responseType = readInt();
                if (responseType == 1) {
                    String result = readString();
                    appendMessage(result + "\n");
                    
                    // 更新窗口标题显示当前用户
                    SwingUtilities.invokeLater(() -> {
                        setTitle("聊天室客户端 - 当前用户[" + username + "]");
                    });
                    
                    // 继续接收后续消息（用户名验证成功、在线用户列表等）
                    // 等待一小段时间让服务器发送完所有初始化消息
                    try {
                        Thread.sleep(200);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                } else {
                    appendMessage("[系统] 登录响应格式错误\n");
                    close();
                    return;
                }

                // 进入消息接收循环
                while (running) {
                    int type = readInt();
                    if (type == -1) break;

                    if (type == 1) {
                        String message = readString();
                        
                        // 检查是否是在线用户列表更新消息
                        if (message.startsWith("[在线用户]")) {
                            parseUserListMessage(message);
                        } else {
                            appendMessage(message + "\n");
                        }
                    } else if (type == 2) {
                        receiveFile();
                    }
                }
            } catch (IOException e) {
                if (running) {
                    appendMessage("\n[系统] 与服务器连接已断开\n");
                }
            } finally {
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("已断开");
                    statusLabel.setForeground(Color.RED);
                    inputField.setEnabled(false);
                    sendButton.setEnabled(false);
                    fileButton.setEnabled(false);
                    connectButton.setEnabled(true);
                    ipField.setEnabled(true);
                    portField.setEnabled(true);
                    usernameField.setEnabled(true);
                    onlineUserListModel.clear();
                    onlineCountLabel.setText("在线人数: 0");
                    // 重置窗口标题
                    setTitle("聊天室客户端");
                });
            }
        }

        /**
         * 接收文件并保存到本地
         */
        private void receiveFile() throws IOException {
            String sender = readString();
            String fileName = readString();
            long fileSize = readLong();
            String time = readString();
            
            double sizeKB = fileSize / 1024.0;
            appendMessage("[文件] " + time + " " + sender + " 发送文件：" + fileName + 
                         " (大小: " + String.format("%.2f", sizeKB) + " KB)，正在接收...\n");
            
            byte[] fileData = readBytes((int) fileSize);
            
            // 选择保存位置
            SwingUtilities.invokeLater(() -> {
                // 创建自定义保存对话框面板
                JPanel panel = new JPanel(new BorderLayout(5, 5));
                panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
                
                JTextField pathField = new JTextField();
                pathField.setFont(new Font("微软雅黑", Font.PLAIN, 12));
                pathField.setColumns(50);
                
                // 设置默认保存路径
                String defaultSaveDir = System.getProperty("user.dir") + File.separator + "received_files";
                File saveDirectory = new File(defaultSaveDir);
                if (!saveDirectory.exists()) {
                    saveDirectory.mkdirs();
                }
                String defaultPath = defaultSaveDir + File.separator + fileName;
                pathField.setText(defaultPath);
                
                JButton browseButton = new JButton("浏览...");
                browseButton.addActionListener(e -> {
                    Win11FileChooser chooser = new Win11FileChooser(Client.this, "保存文件", false);
                    chooser.setVisible(true);
                    File selected = chooser.getSelectedFile();
                    if (selected != null) {
                        pathField.setText(selected.getAbsolutePath());
                    }
                });

                panel.add(new JLabel("请输入保存路径："), BorderLayout.NORTH);
                panel.add(pathField, BorderLayout.CENTER);
                panel.add(browseButton, BorderLayout.EAST);
                
                int result = JOptionPane.showConfirmDialog(Client.this, panel, "保存文件", 
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
                
                if (result == JOptionPane.OK_OPTION) {
                    String savePath = pathField.getText().trim();
                    
                    if (savePath.isEmpty()) {
                        appendMessage("[文件] 保存路径不能为空\n");
                        return;
                    }
                    
                    // 处理路径中的反斜杠
                    savePath = savePath.replace("\\\\", "\\");
                    
                    // 确保目录存在
                    File saveFile = new File(savePath);
                    File parentDir = saveFile.getParentFile();
                    if (parentDir != null && !parentDir.exists()) {
                        parentDir.mkdirs();
                    }
                    
                    try (FileOutputStream fos = new FileOutputStream(saveFile)) {
                        fos.write(fileData);
                        appendMessage("[文件] 文件已保存至：" + savePath + "\n");
                        
                        // 使用非模态对话框，确俜timer能正常工作
                        JDialog successDialog = new JDialog(Client.this, "文件保存成功", false);
                        successDialog.setLayout(new BorderLayout());
                        successDialog.setSize(300, 100);
                        successDialog.setLocationRelativeTo(Client.this);
                        successDialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
                        
                        JLabel messageLabel = new JLabel("文件保存成功！", SwingConstants.CENTER);
                        messageLabel.setFont(new Font("微软雅黑", Font.PLAIN, 14));
                        messageLabel.setBorder(BorderFactory.createEmptyBorder(20, 10, 20, 10));
                        
                        successDialog.add(messageLabel, BorderLayout.CENTER);
                        
                        // 创建定时器，1秒后自动关闭对话框
                        Timer timer = new Timer(1000, new ActionListener() {
                            public void actionPerformed(ActionEvent e) {
                                successDialog.dispose();
                            }
                        });
                        timer.setRepeats(false);
                        timer.start();
                        
                        // 显示对话框（非模态）
                        successDialog.setVisible(true);
                        
                    } catch (IOException e) {
                        appendMessage("[文件] 保存文件失败：" + e.getMessage() + "\n");
                    }
                } else {
                    appendMessage("[文件] 已取消保存\n");
                }
            });
        }

        private long readLong() throws IOException {
            byte[] b = new byte[8];
            int read = 0;
            while (read < 8) {
                int n = in.read(b, read, 8 - read);
                if (n == -1) return -1;
                read += n;
            }
            return ((long)(b[0] & 0xFF) << 56) | ((long)(b[1] & 0xFF) << 48) |
                   ((long)(b[2] & 0xFF) << 40) | ((long)(b[3] & 0xFF) << 32) |
                   ((long)(b[4] & 0xFF) << 24) | ((long)(b[5] & 0xFF) << 16) |
                   ((long)(b[6] & 0xFF) << 8) | ((long)(b[7] & 0xFF));
        }
    }

    /**
     * 将整数转换为4字节数组（大端序）
     */
    private byte[] intToBytes(int value) {
        return new byte[] {
            (byte)(value >> 24), (byte)(value >> 16),
            (byte)(value >> 8), (byte)value
        };
    }

    /**
     * 将长整数转换为8字节数组（大端序）
     */
    private byte[] longToBytes(long value) {
        return new byte[] {
            (byte)(value >> 56), (byte)(value >> 48),
            (byte)(value >> 40), (byte)(value >> 32),
            (byte)(value >> 24), (byte)(value >> 16),
            (byte)(value >> 8), (byte)value
        };
    }

    /**
     * 关闭连接
     */
    private void close() {
        running = false;
        try {
            if (in != null) in.close();
            if (out != null) out.close();
            if (socket != null) socket.close();
        } catch (IOException e) {}
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Client client = new Client();
            client.setVisible(true);
        });
    }
}
