public class DispatcherThread extends Thread {
    private final BoundedBuffer buffer;
    private final ServerApp server;
    private volatile boolean running = true;

    public DispatcherThread(BoundedBuffer buffer, ServerApp server) {
        this.buffer = buffer;
        this.server = server;
    }

    @Override
    public void run() {
        try {
            while (running) {
                Request req = buffer.take();
                WorkerThread worker = new WorkerThread(req, server);
                worker.start();
                
                if (req.getData().equals("STOP")) {
                    break;
                }
            }
        } catch (InterruptedException e) {}
    }

    public void shutdown() {
        running = false;
        this.interrupt();
    }
}
