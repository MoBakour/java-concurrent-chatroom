public class Request {
    private final ClientHandler sender;
    private final String data;

    public Request(ClientHandler sender, String data) {
        this.sender = sender;
        this.data = data;
    }

    public ClientHandler getSender() {
        return sender;
    }

    public String getData() {
        return data;
    }
}
