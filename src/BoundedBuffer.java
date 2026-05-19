public class BoundedBuffer {
    private final Request[] buffer;
    private int putPtr = 0;
    private int takePtr = 0;
    private int count = 0;

    public BoundedBuffer(int size) {
        this.buffer = new Request[size];
    }

    public synchronized void put(Request req) throws InterruptedException {
        while (count == buffer.length) {
            wait();
        }
        buffer[putPtr] = req;
        putPtr = (putPtr + 1) % buffer.length;
        count++;
        notifyAll();
    }

    public synchronized Request take() throws InterruptedException {
        while (count == 0) {
            wait();
        }
        Request req = buffer[takePtr];
        buffer[takePtr] = null;
        takePtr = (takePtr + 1) % buffer.length;
        count--;
        notifyAll();
        return req;
    }
}
