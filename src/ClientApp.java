import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

public class ClientApp extends JFrame {
    private JPanel cardPanel;
    private CardLayout cardLayout;

    // login components
    private JTextField ipField;
    private JTextField portField;
    private JTextField usernameField;
    private JButton loginBtn;

    // chat components
    private JTextArea chatArea;
    private JTextField messageField;
    private JButton sendBtn;
    private JButton exitBtn;
    private JList<String> activeUsersList;
    private DefaultListModel<String> activeUsersModel;

    // connection variables
    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private ClientReceiver receiver;
    private volatile boolean isConnected = false;

    public ClientApp() {
        setTitle("SWE002 Chat Client");
        setSize(650, 450);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        initUI();
    }

    private void initUI() {
        cardLayout = new CardLayout();
        cardPanel = new JPanel(cardLayout);

        // login panel
        JPanel loginPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0;
        loginPanel.add(new JLabel("Server IP Address:"), gbc);
        gbc.gridx = 1;
        ipField = new JTextField("127.0.0.1", 15);
        loginPanel.add(ipField, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        loginPanel.add(new JLabel("Port Number:"), gbc);
        gbc.gridx = 1;
        portField = new JTextField("12345", 15);
        loginPanel.add(portField, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        loginPanel.add(new JLabel("Username:"), gbc);
        gbc.gridx = 1;
        usernameField = new JTextField("", 15);
        loginPanel.add(usernameField, gbc);

        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.CENTER;
        loginBtn = new JButton("Login");
        loginPanel.add(loginBtn, gbc);

        // chat panel
        JPanel chatPanel = new JPanel(new BorderLayout());

        // chat area
        JPanel chatCenterPanel = new JPanel(new BorderLayout(5, 5));
        chatCenterPanel.setBorder(BorderFactory.createTitledBorder("Chat Messages Area"));
        chatArea = new JTextArea();
        chatArea.setEditable(false);
        chatCenterPanel.add(new JScrollPane(chatArea), BorderLayout.CENTER);

        // message input
        JPanel inputPanel = new JPanel(new BorderLayout(5, 5));
        messageField = new JTextField();
        sendBtn = new JButton("Send");
        inputPanel.add(messageField, BorderLayout.CENTER);
        inputPanel.add(sendBtn, BorderLayout.EAST);
        chatCenterPanel.add(inputPanel, BorderLayout.SOUTH);

        // user list
        JPanel chatEastPanel = new JPanel(new BorderLayout(5, 5));
        chatEastPanel.setBorder(BorderFactory.createTitledBorder("Active Users"));
        chatEastPanel.setPreferredSize(new Dimension(180, 0));

        activeUsersModel = new DefaultListModel<>();
        activeUsersList = new JList<>(activeUsersModel);
        chatEastPanel.add(new JScrollPane(activeUsersList), BorderLayout.CENTER);

        exitBtn = new JButton("Exit");
        chatEastPanel.add(exitBtn, BorderLayout.SOUTH);

        chatPanel.add(chatCenterPanel, BorderLayout.CENTER);
        chatPanel.add(chatEastPanel, BorderLayout.EAST);

        // add views to cardPanel container
        cardPanel.add(loginPanel, "LOGIN");
        cardPanel.add(chatPanel, "CHAT");
        add(cardPanel);

        // action listeners using traditional inner classes
        loginBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                performLogin();
            }
        });

        sendBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                sendMessage();
            }
        });

        messageField.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                sendMessage();
            }
        });

        exitBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                performExit();
            }
        });
    }

    private void performLogin() {
        String ip = ipField.getText().trim();
        String portStr = portField.getText().trim();
        String username = usernameField.getText().trim();

        if (ip.isEmpty() || portStr.isEmpty() || username.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please fill in all the fields.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try {
            int port = Integer.parseInt(portStr);
            socket = new Socket(ip, port);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = new PrintWriter(socket.getOutputStream(), true);
            isConnected = true;

            // start background receiver thread
            receiver = new ClientReceiver();
            receiver.start();

            // send login protocol message
            out.println("LOGIN:" + username);
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Port number must be a valid integer.", "Error", JOptionPane.ERROR_MESSAGE);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Could not connect to server: " + ex.getMessage(), "Connection Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void sendMessage() {
        String msg = messageField.getText().trim();
        if (!msg.isEmpty() && isConnected) {
            out.println("MSG:" + msg);
            messageField.setText("");
            messageField.requestFocus();
        }
    }

    private void performExit() {
        if (isConnected) {
            out.println("LOGOUT");
        }
        cleanup();
        showLoginPanel();
    }

    private void showLoginPanel() {
        isConnected = false;
        chatArea.setText("");
        activeUsersModel.clear();
        cardLayout.show(cardPanel, "LOGIN");
    }

    private void cleanup() {
        isConnected = false;
        try {
            if (in != null) in.close();
            if (out != null) out.close();
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException e) {}
    }

    // client receiver thread
    private class ClientReceiver extends Thread {
        @Override
        public void run() {
            try {
                String line;
                while (isConnected && (line = in.readLine()) != null) {
                    final String message = line;
                    if (message.equals("LOGIN_SUCCESS")) {
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override
                            public void run() {
                                cardLayout.show(cardPanel, "CHAT");
                            }
                        });
                    } else if (message.startsWith("ERROR:")) {
                        String errMsg = message.substring(6);
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override
                            public void run() {
                                JOptionPane.showMessageDialog(ClientApp.this, errMsg, "Login Error", JOptionPane.ERROR_MESSAGE);
                                showLoginPanel();
                            }
                        });
                        break;
                    } else if (message.startsWith("SYS:")) {
                        String sysMsg = message.substring(4);
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override
                            public void run() {
                                chatArea.append("[System] " + sysMsg + "\n");
                            }
                        });
                    } else if (message.startsWith("MSG:")) {
                        String chatMsg = message.substring(4);
                        String[] parts = chatMsg.split(":", 2);
                        if (parts.length == 2) {
                            String sender = parts[0];
                            String text = parts[1];
                            SwingUtilities.invokeLater(new Runnable() {
                                @Override
                                public void run() {
                                    chatArea.append(sender + ": " + text + "\n");
                                }
                            });
                        }
                    } else if (message.startsWith("USERLIST:")) {
                        String userListStr = message.substring(9);
                        String[] users = userListStr.isEmpty() ? new String[0] : userListStr.split(",");
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override
                            public void run() {
                                activeUsersModel.clear();
                                for (String u : users) {
                                    activeUsersModel.addElement(u);
                                }
                            }
                        });
                    } else if (message.equals("KICKED")) {
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override
                            public void run() {
                                JOptionPane.showMessageDialog(ClientApp.this, "You have been kicked by the server.", "Kicked", JOptionPane.WARNING_MESSAGE);
                                showLoginPanel();
                            }
                        });
                        break;
                    } else if (message.equals("SHUTDOWN")) {
                        SwingUtilities.invokeLater(new Runnable() {
                            @Override
                            public void run() {
                                JOptionPane.showMessageDialog(ClientApp.this, "The server has shut down.", "Disconnected", JOptionPane.INFORMATION_MESSAGE);
                                showLoginPanel();
                            }
                        });
                        break;
                    }
                }
            } catch (IOException e) {
                if (isConnected) {
                    SwingUtilities.invokeLater(new Runnable() {
                        @Override
                        public void run() {
                            JOptionPane.showMessageDialog(ClientApp.this, "Connection lost.", "Disconnected", JOptionPane.ERROR_MESSAGE);
                            showLoginPanel();
                        }
                    });
                }
            } finally {
                cleanup();
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                new ClientApp().setVisible(true);
            }
        });
    }
}
