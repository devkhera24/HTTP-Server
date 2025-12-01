# HTTP Server From Scratch — Java (Raw Sockets)

DECLARATION - To the OSC core member checking this, I declare that i used GPT for coding components but i am myself clear with what each and every code block does in my system and with the complete architecture of HTTP server

## Overview
This project is a fully custom **HTTP/1.1 server** built completely from scratch in Java using **only sockets and standard library I/O**.  
No frameworks, no HTTP helpers — everything (parsing, routing, JSON storage, concurrency, headers, status codes) is implemented manually.

The goal was to understand exactly how HTTP works underneath modern frameworks.

---

# Features Implemented

## ✔ Core Requirements
### 1. HTTP Server Listening on Port 8080  
Uses `ServerSocket` to accept incoming TCP connections.

### 2. Manual HTTP Request Parsing  
- Reads request line: `METHOD PATH VERSION`  
- Reads headers into a map  
- Reads body (POST JSON) using `BufferedReader` to avoid lost bytes  

### 3. Supported Methods  
- **GET**
- **POST**
- **DELETE** (chosen as the required extra method)

### 4. Implemented Endpoints
| Endpoint | Description |
|---------|-------------|
| **GET /** | Returns welcome message |
| **GET /echo?message=...** | Returns decoded message parameter |
| **POST /data** | Stores JSON in memory, returns new ID |
| **GET /data** | Returns all stored JSON as a JSON array |
| **GET /data/:id** | Returns stored record with ID |
| **DELETE /data/:id** | Deletes record with ID |

### 5. Response Formatting
Server generates correct HTTP responses with:
- Status line  
- Content-Type  
- Content-Length  
- **Date header (RFC1123)**  
- **Location header** for POST-created resources  

### 6. Implemented Status Codes
- **200 OK**
- **201 Created**
- **400 Bad Request**
- **404 Not Found**
- **500 Internal Server Error**

---

# Bonus Features Implemented (2 Required → 2 Done)

## 1. Concurrency (Thread-per-Connection)
Each client is handled in its own thread:
```java
new Thread(() -> handleClient(client)).start();

Allows multiple simultaneous requests (parallel POST, GET, DELETE).

2. Logging Middleware

After sending every response, server prints:

<time> - <METHOD> <PATH> -> <STATUS> (<content-type>)


Acts like a lightweight access log.


My Understanding 

Key things I learned:
1. An HTTP server is just a TCP socket

The server waits on a port and receives plain text. Nothing is structured unless I parse it.

2. The request line defines everything

GET /path HTTP/1.1 tells the server:

what the client wants

where they want it

what rules to follow

3. Headers matter

Content-Length must be correct or POST bodies fail.
Content-Type determines how to interpret data.
A blank line separates headers from the body.

4. Reading the body is tricky

Using both BufferedReader and raw InputStream caused issues — I learned why buffering matters and fixed it.

5. Routing is just string matching

This helped me understand what frameworks like Express or Spring actually do behind the curtain.

6. Concurrency is necessary for real servers

Without threads, one slow client would block everyone else.

7. JSON storage doesn’t need a DB

A simple ConcurrentHashMap + AtomicInteger was enough to mimic small REST behavior.

This project gave me a strong foundation on how HTTP servers really work internally.
