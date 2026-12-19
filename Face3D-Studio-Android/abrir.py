"""Sirve solo index.html en la interfaz de bucle local."""

from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
import shutil
import webbrowser

page = Path(__file__).with_name("index.html")


class App(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path not in ("/", "/index.html"):
            self.send_error(404)
            return
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(page.stat().st_size))
        self.send_header("Cache-Control", "no-store")
        self.send_header("Permissions-Policy", "camera=(self), microphone=()")
        self.end_headers()
        with page.open("rb") as f:
            shutil.copyfileobj(f, self.wfile)

    def log_message(self, *args):
        pass


if __name__ == "__main__":
    if not page.exists():
        raise SystemExit("Coloca index.html junto a abrir.py")
    with ThreadingHTTPServer(("127.0.0.1", 8765), App) as server:
        url = "http://127.0.0.1:8765"
        print(url, "· Ctrl+C para cerrar")
        webbrowser.open(url)
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            pass
