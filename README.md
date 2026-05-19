# SWE002 - Concurrent and Real-Time Programming in Java

## Midterm Project: Java Network Chat Room

- **Student Name:** Mohamed Bakour
- **Student ID:** 220911218

**Project on GitHub:** [MoBakour/java-concurrent-chatroom](https://github.com/MoBakour/java-concurrent-chatroom)

---

### 1. How to Compile and Run the Applications

Make sure you have the Java Development Kit (JDK) installed on your system.

1. Open a terminal in the project directory:
    ```bash
    cd c:\Users\user\Desktop\java-hw
    ```
2. Compile all Java source files to bin folder:
    ```bash
    javac src/*.java -d bin
    ```
3. Start the Server application:
    ```bash
    java -cp bin ServerApp
    ```
4. Start one or more Client applications in separate terminal windows:
    ```bash
    java -cp bin ClientApp
    ```

---

### 2. Important Notes about the Implementation

- **Bounded Buffer:** Custom queue using `synchronized`, `wait()`, and `notifyAll()` to handle producer-consumer flow.
- **Message Protocol:** Simple string protocol using prefixes to exchange info:
    - `LOGIN:<username>`: Request to join.
    - `LOGIN_SUCCESS` / `ERROR:<msg>`: Login results.
    - `MSG:<msg>`: Message from client.
    - `MSG:<sender>:<msg>`: Server broadcast of message.
    - `LOGOUT`: Client exits.
    - `USERLIST:<csv>`: List of active users.
    - `KICK:<username>`: Kick user command.
    - `KICKED` / `SHUTDOWN`: Server disconnect signals.

---

### 3. General Structure of the Code

Here are the classes used in the project:

1. **`BoundedBuffer.java`**: The fixed-size queue for requests. Threads block when full or empty.
2. **`Request.java`**: A small wrapper class. Holds the client handler who sent the data and the raw string text.
3. **`ClientHandler.java`**: Producer thread for each client socket. Reads input and puts it into the buffer.
4. **`DispatcherThread.java`**: Consumer thread. Takes requests from the buffer and starts worker threads to run them.
5. **`WorkerThread.java`**: Decodes and runs the requests. Updates UI lists and broadcasts text back to clients.
6. **`ServerApp.java`**: Starts the server socket, handles UI layout (logs, user list, buttons), and starts the server threads.
7. **`ClientApp.java`**: The client window. Uses `CardLayout` to switch from login to chat, and runs a thread to listen for server messages.

---

### 4. Project Flowcharts

#### Flowchart 1: Client-Server Thread Interaction (Producer-Consumer Pattern)

![Producer-Consumer Flowchart](docs/producer_consumer_flowchart.png)

#### Flowchart 2: Server Startup & Listening Flow

![Server Startup Flowchart](docs/server_startup_flowchart.png)
