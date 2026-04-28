import http.server
import socketserver
import json
import cgi
import os
import uuid
from video_generator import create_3d_video

# Define the port
PORT = 8000
UPLOAD_DIR = "uploads"
OUTPUT_DIR = "outputs"

# Create directories if they don't exist
if not os.path.exists(UPLOAD_DIR):
    os.makedirs(UPLOAD_DIR)
if not os.path.exists(OUTPUT_DIR):
    os.makedirs(OUTPUT_DIR)

class Mock3DConversionHandler(http.server.SimpleHTTPRequestHandler):
    def end_headers(self):
        # Enable CORS since frontend might run on a different port/protocol
        self.send_header('Access-Control-Allow-Origin', '*')
        self.send_header('Access-Control-Allow-Methods', 'POST, GET, OPTIONS')
        self.send_header('Access-Control-Allow-Headers', 'Content-Type')
        super().end_headers()

    def do_OPTIONS(self):
        self.send_response(200)
        self.end_headers()

    def do_POST(self):
        if self.path == '/api/convert':
            content_type = self.headers.get('Content-Type')
            
            if content_type and 'multipart/form-data' in content_type:
                # Setup environment to let cgi parse the parts
                form = cgi.FieldStorage(
                    fp=self.rfile,
                    headers=self.headers,
                    environ={'REQUEST_METHOD': 'POST',
                             'CONTENT_TYPE': self.headers['Content-Type'],
                             }
                )

                if "image" in form:
                    image_field = form["image"]
                    if image_field.file:
                        # Save the uploaded file
                        ext = os.path.splitext(image_field.filename)[1]
                        if not ext: ext = ".jpg"
                        unique_id = str(uuid.uuid4())[:8]
                        filepath = os.path.join(UPLOAD_DIR, f"input_{unique_id}{ext}")
                        
                        with open(filepath, 'wb') as f:
                            f.write(image_field.file.read())
                        print(f"File uploaded successfully: {filepath}")

                        # Generate Video
                        output_filename = f"video_{unique_id}.mp4"
                        output_path = os.path.join(OUTPUT_DIR, output_filename)
                        
                        try:
                            # This takes ~2-5s to process depending on specs
                            create_3d_video(filepath, output_path, duration=3.0, fps=30)
                            
                            response_data = {
                                "status": "success",
                                "message": "Image successfully converted to 3D video.",
                                "videoUrl": f"http://localhost:{PORT}/outputs/{output_filename}" 
                            }
                        except Exception as e:
                            response_data = {
                                "status": "error",
                                "message": f"Server encountered an error during generation: {str(e)}"
                            }

                        self.send_response(200)
                        self.send_header('Content-Type', 'application/json')
                        self.end_headers()
                        self.wfile.write(json.dumps(response_data).encode('utf-8'))
                        return

            # Bad Request
            self.send_response(400)
            self.send_header('Content-Type', 'application/json')
            self.end_headers()
            self.wfile.write(json.dumps({"error": "Invalid request. Please upload an image."}).encode('utf-8'))
        else:
            self.send_response(404)
            self.end_headers()

# Start the server
with socketserver.TCPServer(("", PORT), Mock3DConversionHandler) as httpd:
    print(f"Real 3D Backend Server running at HTTP port {PORT}")
    print(f"Ready to generate videos via /api/convert...")
    httpd.serve_forever()
