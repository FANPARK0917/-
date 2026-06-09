package work06;

import java.io.*;
import java.net.*;
import java.util.*;
import javax.swing.*;
import java.awt.*;

/**
 * 客户端处理器 - 处理单个客户端的所有通信
 */
class ClientHandler implements Runnable {
    private Socket socket;
    private InputStream in;
    private OutputStream out;
    private String username;
    private Server server;

    public ClientHandler(Socket socket, Server server) throws IOException {
        this.socket = socket;
        this.in = socket.getInputStream();
        this.out = socket.getOutputStream();
        this.server = server;
    }

    public String getUsername() {
        return username;
    }

    /**
     * 发送文本消息给客户端
     */
    public void sendTextMessage(String message) {
        try {
            byte[] msgBytes = message.getBytes("UTF-8");
            out.write(intToBytes(1));
            out.write(intToBytes(msgBytes.length));
            out.write(msgBytes);
            out.flush();
        } catch (IOException e) {
            server.appendLog("发送消息失败给 " + username);
        }
    }

    /**
     * 发送文件消息给客户端
     */
    public void sendFileMessage(String sender, String fileName, byte[] fileData, String time) {
        try {
            out.write(intToBytes(2));
            writeString(sender);
            writeString(fileName);
            out.write(longToBytes(fileData.length));
            writeString(time);
            out.write(fileData);
            out.flush();
        } catch (IOException e) {
            server.appendLog("发送文件失败给 " + username);
        }
    }

    /**
     * 处理客户端的整个生命周期：登录、消息收发
     */
    @Override
    public void run() {
        try {
            sendTextMessage("请输入用户名：");
            
            this.username = readString();
            
            if (!server.addUser(this)) {
                sendTextMessage("用户名已存在，连接断开");
                close();
                return;
            }
            
            sendTextMessage("登录成功，欢迎进入聊天室！");
            sendTextMessage("用户名验证成功");
            
            // 发送当前在线用户列表
            server.broadcastOnlineUserList();
            
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

            while (true) {
                int type = readInt();
                if (type == -1) break;

                if (type == 1) {
                    String target = readString();
                    String content = readString();
                    server.handleTextMessage(username, target, content, this);
                } else if (type == 2) {
                    String target = readString();
                    String fileName = readString();
                    long fileSize = readLong();
                    
                    if (fileSize > 50 * 1024 * 1024) {
                        sendTextMessage("[系统] 文件过大（最大50MB），拒绝接收");
                        skipBytes(fileSize);
                        continue;
                    }
                    
                    byte[] fileData = readBytes((int) fileSize);
                    server.handleFileMessage(username, target, fileName, fileData, this);
                } else if (type == 3) {
                    break;
                }
            }
        } catch (IOException e) {
            server.appendLog("客户端 " + username + " 异常断开：" + e.getMessage());
        } finally {
            close();
            server.removeUser(username);
        }
    }

    private void writeString(String str) throws IOException {
        byte[] bytes = str.getBytes("UTF-8");
        out.write(intToBytes(bytes.length));
        out.write(bytes);
    }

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

    private String readString() throws IOException {
        int len = readInt();
        if (len <= 0) return "";
        return new String(readBytes(len), "UTF-8");
    }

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

    private void skipBytes(long n) throws IOException {
        long skipped = 0;
        while (skipped < n) {
            long s = in.skip(n - skipped);
            if (s <= 0) break;
            skipped += s;
        }
    }

    /**
     * 关闭连接，释放资源
     */
    public void close() {
        try {
            if (in != null) in.close();
            if (out != null) out.close();
            if (socket != null) socket.close();
        } catch (IOException e) {
            server.appendLog("关闭连接时出错");
        }
    }

    private byte[] intToBytes(int value) {
        return new byte[] {
            (byte)(value >> 24), (byte)(value >> 16),
            (byte)(value >> 8), (byte)value
        };
    }

    private byte[] longToBytes(long value) {
        return new byte[] {
            (byte)(value >> 56), (byte)(value >> 48),
            (byte)(value >> 40), (byte)(value >> 32),
            (byte)(value >> 24), (byte)(value >> 16),
            (byte)(value >> 8), (byte)value
        };
    }
}

/**
 * 服务器主类 - GUI版本，监听端口、管理在线用户
 */
public class Server extends JFrame {
    private static final int PORT = 8888;
    private ArrayList<ClientHandler> onlineUsers = new ArrayList<>();
    private JTextArea logArea;
    private DefaultListModel<String> userListModel;
    private JList<String> userList;
    private ServerSocket serverSocket;
    private volatile boolean running = true;

    public Server() {
        initGUI();
    }

    /**
     * 初始化GUI界面
     */
    private void initGUI() {
        setTitle("聊天室服务器");
        setSize(800, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // 左侧：在线用户列表
        userListModel = new DefaultListModel<>();
        userList = new JList<>(userListModel);
        JScrollPane userScrollPane = new JScrollPane(userList);
        userScrollPane.setPreferredSize(new Dimension(150, 0));
        
        JPanel userPanel = new JPanel(new BorderLayout());
        userPanel.setBorder(BorderFactory.createTitledBorder("在线用户"));
        userPanel.add(userScrollPane, BorderLayout.CENTER);

        // 右侧：日志区域
        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setFont(new Font("微软雅黑", Font.PLAIN, 12));
        JScrollPane logScrollPane = new JScrollPane(logArea);
        logScrollPane.setBorder(BorderFactory.createTitledBorder("服务器日志"));

        // 底部控制按钮
        JPanel controlPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton startButton = new JButton("启动服务器");
        JButton stopButton = new JButton("停止服务器");
        JButton clearButton = new JButton("清空日志");
        
        startButton.addActionListener(e -> startServer());
        stopButton.addActionListener(e -> stopServer());
        clearButton.addActionListener(e -> logArea.setText(""));
        
        controlPanel.add(startButton);
        controlPanel.add(stopButton);
        controlPanel.add(clearButton);

        mainPanel.add(userPanel, BorderLayout.WEST);
        mainPanel.add(logScrollPane, BorderLayout.CENTER);
        mainPanel.add(controlPanel, BorderLayout.SOUTH);

        add(mainPanel);
    }

    /**
     * 添加日志消息
     */
    public void appendLog(String message) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(message + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    /**
     * 更新在线用户列表
     */
    private void updateUserList() {
        SwingUtilities.invokeLater(() -> {
            userListModel.clear();
            synchronized (onlineUsers) {
                for (ClientHandler handler : onlineUsers) {
                    userListModel.addElement(handler.getUsername());
                }
            }
        });
    }

    /**
     * 启动服务器
     */
    private void startServer() {
        if (serverSocket != null && !serverSocket.isClosed()) {
            JOptionPane.showMessageDialog(this, "服务器已经在运行！", "提示", JOptionPane.WARNING_MESSAGE);
            return;
        }

        running = true;
        appendLog("服务器启动，监听端口：" + PORT);
        
        Thread serverThread = new Thread(() -> {
            try {
                serverSocket = new ServerSocket(PORT);
                while (running) {
                    Socket socket = serverSocket.accept();
                    appendLog("新客户端连接：" + socket.getInetAddress());
                    new Thread(new ClientHandler(socket, this)).start();
                }
            } catch (IOException e) {
                if (running) {
                    appendLog("服务器错误：" + e.getMessage());
                }
            }
        });
        serverThread.setDaemon(true);
        serverThread.start();
    }

    /**
     * 停止服务器
     */
    private void stopServer() {
        running = false;
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
            // 关闭所有客户端连接
            synchronized (onlineUsers) {
                for (ClientHandler handler : onlineUsers) {
                    handler.close();
                }
                onlineUsers.clear();
            }
            updateUserList();
            appendLog("服务器已停止");
        } catch (IOException e) {
            appendLog("停止服务器时出错：" + e.getMessage());
        }
    }

    /**
     * 添加新用户到在线列表
     */
    public synchronized boolean addUser(ClientHandler handler) {
        for (ClientHandler user : onlineUsers) {
            if (user.getUsername().equals(handler.getUsername())) {
                return false;
            }
        }
        onlineUsers.add(handler);
        updateUserList();
        broadcastSystemMessage("[系统] " + handler.getUsername() + " 加入了聊天室", handler);
        appendLog("用户 " + handler.getUsername() + " 已加入");
        return true;
    }

    /**
     * 从在线列表中移除用户
     */
    public synchronized void removeUser(String username) {
        for (int i = 0; i < onlineUsers.size(); i++) {
            ClientHandler h = onlineUsers.get(i);
            if (h.getUsername().equals(username)) {
                onlineUsers.remove(i);
                break;
            }
        }
        updateUserList();
        broadcastSystemMessage("[系统] " + username + " 离开了聊天室", null);
        appendLog("用户 " + username + " 已离开");
    }

    /**
     * 广播在线用户列表给所有客户端
     */
    public synchronized void broadcastOnlineUserList() {
        StringBuilder userListBuilder = new StringBuilder("[在线用户]");
        for (int i = 0; i < onlineUsers.size(); i++) {
            if (i > 0) {
                userListBuilder.append(",");
            }
            userListBuilder.append(onlineUsers.get(i).getUsername());
        }
        String userListMessage = userListBuilder.toString();
        for (ClientHandler h : onlineUsers) {
            h.sendTextMessage(userListMessage);
        }
    }

    /**
     * 处理文本消息（群聊或私聊）
     */
    public void handleTextMessage(String sender, String target, String content, ClientHandler senderHandler) {
        if ("all".equals(target)) {
            broadcastMessage(sender, content, senderHandler);
        } else {
            privateMessage(sender, target, content);
        }
    }

    /**
     * 处理文件消息（群发或私发）
     */
    public void handleFileMessage(String sender, String target, String fileName, byte[] fileData, ClientHandler senderHandler) {
        if ("all".equals(target)) {
            broadcastFile(sender, fileName, fileData, senderHandler);
        } else {
            privateFile(sender, target, fileName, fileData);
        }
    }

    /**
     * 广播文本消息给所有在线用户
     */
    public void broadcastMessage(String sender, String content, ClientHandler senderHandler) {
        String message = "[群聊] " + new Date().toString() + " " + sender + ": " + content;
        appendLog(message);
        synchronized (onlineUsers) {
            for (ClientHandler h : onlineUsers) {
                h.sendTextMessage(message);
            }
        }
    }

    /**
     * 发送私聊消息
     */
    public void privateMessage(String sender, String target, String content) {
        ClientHandler targetHandler = findUser(target);
        String time = new Date().toString();
        
        if (targetHandler != null) {
            String privateMsg = "[单聊] " + time + " " + sender + " -> " + target + ": " + content;
            appendLog(privateMsg);
            targetHandler.sendTextMessage(privateMsg);
            
            ClientHandler senderHandler = findUser(sender);
            if (senderHandler != null) {
                senderHandler.sendTextMessage("[系统] 已发送私聊消息给 " + target);
            }
        } else {
            ClientHandler senderHandler = findUser(sender);
            if (senderHandler != null) {
                senderHandler.sendTextMessage("[系统] 用户 " + target + " 不在线");
            }
        }
    }

    /**
     * 广播文件给所有在线用户
     */
    public void broadcastFile(String sender, String fileName, byte[] fileData, ClientHandler exclude) {
        String time = new Date().toString();
        double sizeKB = fileData.length / 1024.0;
        String fileInfo = "[文件广播] " + sender + " 发送文件: " + fileName + " (大小: " + sizeKB + " KB)";
        appendLog(fileInfo);
        synchronized (onlineUsers) {
            for (ClientHandler h : onlineUsers) {
                h.sendFileMessage(sender, fileName, fileData, time);
            }
        }
    }

    /**
     * 私发文件给指定用户
     */
    public void privateFile(String sender, String target, String fileName, byte[] fileData) {
        ClientHandler targetHandler = findUser(target);
        String time = new Date().toString();
        
        if (targetHandler != null) {
            String fileInfo = "[文件私聊] " + sender + " -> " + target + ": " + fileName;
            appendLog(fileInfo);
            targetHandler.sendFileMessage(sender, fileName, fileData, time);
            
            ClientHandler senderHandler = findUser(sender);
            if (senderHandler != null) {
                senderHandler.sendTextMessage("[系统] 文件 " + fileName + " 已发送给 " + target);
            }
        } else {
            ClientHandler senderHandler = findUser(sender);
            if (senderHandler != null) {
                senderHandler.sendTextMessage("[系统] 用户 " + target + " 不在线，无法发送文件");
            }
        }
    }

    /**
     * 根据用户名查找在线用户
     */
    private synchronized ClientHandler findUser(String username) {
        for (int i = 0; i < onlineUsers.size(); i++) {
            ClientHandler h = onlineUsers.get(i);
            if (h.getUsername().equals(username)) {
                return h;
            }
        }
        return null;
    }

    /**
     * 广播系统消息给所有在线用户
     */
    private void broadcastSystemMessage(String message, ClientHandler exclude) {
        synchronized (onlineUsers) {
            for (ClientHandler h : onlineUsers) {
                if (h != exclude) {
                    h.sendTextMessage(message);
                }
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Server server = new Server();
            server.setVisible(true);
        });
    }
}