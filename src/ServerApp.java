import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;


public class ServerApp extends JFrame {
    private JTextField portField;
    private JButton startBtn;
    private JButton stopBtn;
    private JTextArea chatArea;
    private JTextArea logArea;
    private JList<String> activeUsersList;
    private DefaultListModel<String> activeUsersModel;
    private JButton kickBtn;

    private ServerSocket serverSocket;
    private BoundedBuffer buffer;
    private DispatcherThread dispatcherThread;
    private AcceptorThread acceptorThread;

    private final List<ClientHandler> clients = new ArrayList<>();
    private volatile boolean isRunning = false;

    public ServerApp() {
        setTitle("SWE002 Chat Room Server");
        setSize(800, 500);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        initUI();
    }

    private void initUI() {
        // top panel
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        topPanel.add(new JLabel("Port Number:"));
        portField = new JTextField("12345", 8);
        topPanel.add(portField);

        startBtn = new JButton("Start Server");
        stopBtn = new JButton("Stop Server");
        stopBtn.setEnabled(false);
        topPanel.add(startBtn);
        topPanel.add(stopBtn);

        // center panel
        JPanel centerPanel = new JPanel(new GridLayout(1, 2, 10, 10));

        JPanel chatPanel = new JPanel(new BorderLayout());
        chatPanel.setBorder(BorderFactory.createTitledBorder("Chat Messages Area"));
        chatArea = new JTextArea();
        chatArea.setEditable(false);
        chatPanel.add(new JScrollPane(chatArea), BorderLayout.CENTER);

        JPanel logPanel = new JPanel(new BorderLayout());
        logPanel.setBorder(BorderFactory.createTitledBorder("Server Log Area"));
        logArea = new JTextArea();
        logArea.setEditable(false);
        logPanel.add(new JScrollPane(logArea), BorderLayout.CENTER);

        centerPanel.add(chatPanel);
        centerPanel.add(logPanel);

        // east panel
        JPanel eastPanel = new JPanel(new BorderLayout(5, 5));
        eastPanel.setBorder(BorderFactory.createTitledBorder("Active Users"));
        eastPanel.setPreferredSize(new Dimension(200, 0));

        activeUsersModel = new DefaultListModel<>();
        activeUsersList = new JList<>(activeUsersModel);
        eastPanel.add(new JScrollPane(activeUsersList), BorderLayout.CENTER);

        kickBtn = new JButton("Kick Selected User");
        kickBtn.setEnabled(false);
        eastPanel.add(kickBtn, BorderLayout.SOUTH);

        // add panels to main JFrame container
        add(topPanel, BorderLayout.NORTH);
        add(centerPanel, BorderLayout.CENTER);
        add(eastPanel, BorderLayout.EAST);

        // action listeners for buttons
        startBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                startServer();
            }
        });

        stopBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                stopServer();
            }
        });

        kickBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                kickUser();
            }
        });
    }

    public List<ClientHandler> getClientsList() {
        return clients;
    }

    public boolean isServerRunning() {
        return isRunning;
    }

    public void log(String message) {
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                logArea.append(message + "\n");
            }
        });
    }

    public void appendChatMessage(String message) {
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                chatArea.append(message + "\n");
            }
        });
    }

    // update active users shown on the server GUI
    public void updateActiveUsersUI() {
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                activeUsersModel.clear();
                synchronized (clients) {
                    for (ClientHandler client : clients) {
                        if (client.getUsername() != null) {
                            activeUsersModel.addElement(client.getUsername());
                        }
                    }
                }
            }
        });
    }

    private void startServer() {
        try {
            int port = Integer.parseInt(portField.getText().trim());
            serverSocket = new ServerSocket(port);
            isRunning = true;

            // initialize bounded buffer
            buffer = new BoundedBuffer(50);

            // start dispatcher thread
            dispatcherThread = new DispatcherThread(buffer, this);
            dispatcherThread.start();

            // start acceptor thread
            acceptorThread = new AcceptorThread();
            acceptorThread.start();

            log("Server started on port: " + port);

            portField.setEnabled(false);
            startBtn.setEnabled(false);
            stopBtn.setEnabled(true);
            kickBtn.setEnabled(true);
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Port number must be a valid integer.", "Format Error", JOptionPane.ERROR_MESSAGE);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Could not start server. Port may be in use: " + ex.getMessage(), "IO Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void stopServer() {
        // stop server from background thread
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    buffer.put(new Request(null, "STOP"));
                } catch (InterruptedException ex) {
                    ex.printStackTrace();
                }
            }
        }).start();
    }

    // executed by the worker thread to cleanly stop the server
    public void stopServerExecution() {
        isRunning = false;

        // close the server socket
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }

        // notify all clients and close connections
        synchronized (clients) {
            for (ClientHandler client : clients) {
                client.sendMessage("SHUTDOWN");
                client.close();
            }
            clients.clear();
        }

        // stop the acceptor and dispatcher threads
        if (acceptorThread != null) {
            acceptorThread.interrupt();
        }
        if (dispatcherThread != null) {
            dispatcherThread.shutdown();
        }

        log("Server stopped.");

        // reset UI components to stopped state
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                activeUsersModel.clear();
                portField.setEnabled(true);
                startBtn.setEnabled(true);
                stopBtn.setEnabled(false);
                kickBtn.setEnabled(false);
            }
        });
    }

    private void kickUser() {
        String selectedUser = activeUsersList.getSelectedValue();
        if (selectedUser == null) {
            JOptionPane.showMessageDialog(this, "Select a user from the Active Users list to kick.", "Selection Required", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        // kick is placed in the buffer from a background thread
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    buffer.put(new Request(null, "KICK:" + selectedUser));
                } catch (InterruptedException ex) {
                    ex.printStackTrace();
                }
            }
        }).start();
    }

    // broadcast a raw protocol message to all logged-in clients
    public void broadcast(String message) {
        synchronized (clients) {
            for (ClientHandler client : clients) {
                if (client.getUsername() != null) {
                    client.sendMessage(message);
                }
            }
        }
    }

    // broadcast the updated active user list to all clients
    public void broadcastUserList() {
        StringBuilder sb = new StringBuilder("USERLIST:");
        synchronized (clients) {
            boolean first = true;
            for (ClientHandler client : clients) {
                if (client.getUsername() != null) {
                    if (!first) {
                        sb.append(",");
                    }
                    sb.append(client.getUsername());
                    first = false;
                }
            }
        }
        broadcast(sb.toString());
    }

    // acceptorThread accepts incoming connections
    private class AcceptorThread extends Thread {
        @Override
        public void run() {
            try {
                while (isRunning) {
                    Socket clientSocket = serverSocket.accept();
                    log("Accepted connection from: " + clientSocket.getRemoteSocketAddress());
                    ClientHandler handler = new ClientHandler(clientSocket, buffer, ServerApp.this);
                    handler.start();
                }
            } catch (IOException e) {}
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                new ServerApp().setVisible(true);
            }
        });
    }
}
