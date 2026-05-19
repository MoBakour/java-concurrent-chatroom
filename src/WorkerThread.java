import java.util.List;

public class WorkerThread extends Thread {
    private final Request request;
    private final ServerApp server;

    public WorkerThread(Request request, ServerApp server) {
        this.request = request;
        this.server = server;
    }

    @Override
    public void run() {
        String data = request.getData();
        ClientHandler sender = request.getSender();

        if (data.startsWith("LOGIN:")) {
            handleLogin(sender, data.substring(6));
        } else if (data.startsWith("MSG:")) {
            handleMessage(sender, data.substring(4));
        } else if (data.equals("LOGOUT")) {
            handleLogout(sender);
        } else if (data.startsWith("KICK:")) {
            handleKick(data.substring(5));
        } else if (data.equals("STOP")) {
            handleStop();
        }
    }

    private void handleLogin(ClientHandler sender, String username) {
        if (sender == null) return;

        username = username.trim();
        if (username.isEmpty() || username.contains(",") || username.contains(":")) {
            sender.sendMessage("ERROR:Username cannot be empty or contain commas/colons");
            sender.close();
            return;
        }

        boolean taken = false;
        List<ClientHandler> clients = server.getClientsList();
        
        // thread-safe check and add user
        synchronized (clients) {
            for (ClientHandler client : clients) {
                if (username.equalsIgnoreCase(client.getUsername())) {
                    taken = true;
                    break;
                }
            }
            if (!taken) {
                sender.setUsername(username);
                clients.add(sender);
            }
        }

        if (taken) {
            sender.sendMessage("ERROR:Username already taken");
            sender.close();
            server.log("Login failed: Username '" + username + "' is already taken.");
        } else {
            sender.sendMessage("LOGIN_SUCCESS");
            server.log("User [" + username + "] logged in.");
            
            // broadcast system message
            server.broadcast("SYS:User [" + username + "] has joined the chat");
            
            // broadcast active user list update
            server.broadcastUserList();
            
            // update server ui list
            server.updateActiveUsersUI();
        }
    }

    private void handleMessage(ClientHandler sender, String text) {
        if (sender != null && sender.getUsername() != null) {
            String username = sender.getUsername();
            // broadcast the message
            server.broadcast("MSG:" + username + ":" + text);
            server.appendChatMessage(username + ": " + text);
        }
    }

    private void handleLogout(ClientHandler sender) {
        if (sender == null) return;

        String username = sender.getUsername();
        boolean removed = false;
        List<ClientHandler> clients = server.getClientsList();

        synchronized (clients) {
            removed = clients.remove(sender);
        }

        if (removed && username != null) {
            server.log("User [" + username + "] logged out.");
            server.broadcast("SYS:User [" + username + "] has left the chat");
            server.broadcastUserList();
            server.updateActiveUsersUI();
        }
        sender.close();
    }

    private void handleKick(String username) {
        ClientHandler target = null;
        List<ClientHandler> clients = server.getClientsList();

        synchronized (clients) {
            for (ClientHandler client : clients) {
                if (username.equals(client.getUsername())) {
                    target = client;
                    break;
                }
            }
        }

        if (target != null) {
            target.sendMessage("KICKED");
            target.close();

            synchronized (clients) {
                clients.remove(target);
            }

            server.log("User [" + username + "] was kicked by the server.");
            server.broadcast("SYS:User [" + username + "] was removed by the server");
            server.broadcastUserList();
            server.updateActiveUsersUI();
        }
    }

    private void handleStop() {
        server.stopServerExecution();
    }
}
