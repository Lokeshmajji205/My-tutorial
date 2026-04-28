import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

public class BackendServer {

    private static final int PORT = 8000;
    private static final String UPLOAD_DIR = "uploads";
    private static final String OUTPUT_DIR = "outputs";

    public static void main(String[] args) throws IOException {
        // Create directories
        Files.createDirectories(Paths.get(UPLOAD_DIR));
        Files.createDirectories(Paths.get(OUTPUT_DIR));

        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/api/convert", new ConvertHandler());
        
        // Context to serve output videos statically
        server.createContext("/outputs", new StaticFileHandler(OUTPUT_DIR));

        server.setExecutor(null); 
        System.out.println("Real 3D Backend Java Server running at HTTP port " + PORT);
        server.start();
    }

    static class ConvertHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            // Enable CORS
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "POST, GET, OPTIONS");
            exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(200, -1);
                return;
            }

            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                try {
                    // Note: In standard Java without Spring Boot configuring multipart parsing 
                    // manually requires reading the input stream boundary. 
                    // For simplicity, we assume we extract the raw file stream here.
                    InputStream is = exchange.getRequestBody();
                    
                    String uniqueId = UUID.randomUUID().toString().substring(0, 8);
                    Path inputPath = Paths.get(UPLOAD_DIR, "input_" + uniqueId + ".jpg");
                    
                    Files.copy(is, inputPath);
                    System.out.println("File uploaded successfully: " + inputPath);

                    String outputFilename = "video_" + uniqueId + ".mp4";
                    String outputPath = Paths.get(OUTPUT_DIR, outputFilename).toString();

                    // Generate the 3D Video
                    VideoGenerator.create3DVideo(inputPath.toString(), outputPath, 3.0, 30);

                    String response = String.format("{\"status\":\"success\", \"videoUrl\":\"http://localhost:%d/outputs/%s\"}", PORT, outputFilename);
                    
                    exchange.getResponseHeaders().add("Content-Type", "application/json");
                    byte[] responseBytes = response.getBytes();
                    exchange.sendResponseHeaders(200, responseBytes.length);
                    
                    OutputStream os = exchange.getResponseBody();
                    os.write(responseBytes);
                    os.close();

                } catch (Exception e) {
                    String error = "{\"status\":\"error\", \"message\":\"" + e.getMessage() + "\"}";
                    exchange.getResponseHeaders().add("Content-Type", "application/json");
                    exchange.sendResponseHeaders(500, error.getBytes().length);
                    OutputStream os = exchange.getResponseBody();
                    os.write(error.getBytes());
                    os.close();
                }
            } else {
                exchange.sendResponseHeaders(404, -1);
            }
        }
    }

    // A simple handler to serve the final MP4 files to the frontend
    static class StaticFileHandler implements HttpHandler {
        private final String baseDir;
        public StaticFileHandler(String baseDir) { this.baseDir = baseDir; }

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            String fileId = exchange.getRequestURI().getPath().replace("/outputs/", "");
            File file = new File(baseDir, fileId);

            if (file.exists()) {
                exchange.getResponseHeaders().add("Content-Type", "video/mp4");
                exchange.sendResponseHeaders(200, file.length());
                OutputStream os = exchange.getResponseBody();
                Files.copy(file.toPath(), os);
                os.close();
            } else {
                exchange.sendResponseHeaders(404, -1);
            }
        }
    }
}
