import http from 'node:http';
import { readFile } from 'node:fs/promises';
import { extname, resolve, relative, isAbsolute } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const root = fileURLToPath(new URL('../frontend/dist/', import.meta.url));
const mime = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css', '.json': 'application/json', '.svg': 'image/svg+xml', '.png': 'image/png', '.jpg': 'image/jpeg', '.webp': 'image/webp', '.ico': 'image/x-icon', '.woff2': 'font/woff2' };

export function createWebServer(gatewayOrigin = 'http://127.0.0.1:8080') {
  return http.createServer(async (req, res) => {
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.setHeader('X-Frame-Options', 'SAMEORIGIN');
    res.setHeader('Referrer-Policy', 'strict-origin-when-cross-origin');
    let pathname;
    let requestUrl;
    try { requestUrl = new URL(req.url, 'http://localhost'); pathname = decodeURIComponent(requestUrl.pathname); }
    catch { res.writeHead(400).end(); return; }
    if (pathname.includes('\0') || pathname.includes('\\') || pathname.split('/').some(p => p.startsWith('.')) || pathname.startsWith('/@')) {
      res.writeHead(404).end(); return;
    }
    if (pathname.startsWith('/api/v1/')) {
      if (Number(req.headers['content-length'] || 0) > 1048576) { res.writeHead(413).end(); return; }
      const headers = { ...req.headers };
      headers['x-forwarded-for'] = req.headers['cf-connecting-ip'] || req.socket.remoteAddress;
      headers['x-forwarded-proto'] = req.headers['x-forwarded-proto'] || 'http';
      // Neu request cung ten mien (same-origin qua proxy/tunnel), xoa Origin de Gateway khong chan nham CORS 403
      if (headers.origin && headers.host) {
        try {
          if (new URL(headers.origin).host.toLowerCase() === String(headers.host).toLowerCase()) {
            delete headers.origin;
          }
        } catch {}
      }
      const upstream = http.request(new URL(requestUrl.pathname + requestUrl.search, gatewayOrigin), { method: req.method, headers }, response => {
        res.writeHead(response.statusCode, { ...response.headers, 'cache-control': 'no-store' });
        response.pipe(res);
      });
      upstream.setTimeout(50000, () => upstream.destroy());
      upstream.on('error', () => {
        if (res.writableEnded) return;
        if (!res.headersSent) res.writeHead(502, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ code: 'GATEWAY_UNAVAILABLE', message: 'Máy chủ đang khởi động, vui lòng thử lại.' }));
      });
      let bytes = 0;
      req.on('data', chunk => {
        bytes += chunk.length;
        if (bytes > 1048576) { req.unpipe(upstream); upstream.destroy(); if (!res.headersSent) res.writeHead(413); res.end(); }
      });
      req.on('aborted', () => upstream.destroy());
      req.pipe(upstream);
      return;
    }
    if (!['GET', 'HEAD'].includes(req.method)) { res.writeHead(405).end(); return; }
    let file = resolve(root, '.' + pathname);
    const fromRoot = relative(root, file);
    if (fromRoot.startsWith('..') || isAbsolute(fromRoot)) { res.writeHead(404).end(); return; }
    if (pathname === '/') file = resolve(root, 'index.html');
    try {
      let data;
      try { data = await readFile(file); }
      catch {
        if (extname(pathname)) { res.writeHead(404).end(); return; }
        file = resolve(root, 'index.html');
        data = await readFile(file);
      }
      res.writeHead(200, {
        'Content-Type': mime[extname(file)] || 'application/octet-stream',
        'Content-Length': data.length,
        'Cache-Control': pathname.startsWith('/assets/') ? 'public, max-age=31536000, immutable' : 'no-cache',
      });
      res.end(req.method === 'HEAD' ? undefined : data);
    } catch { res.writeHead(503).end('Frontend build is not available.'); }
  });
}

if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href) {
  const port = Number(process.env.WEB_PORT || 4173);
  createWebServer().listen(port, '127.0.0.1', () => console.log(`ESportKing build: http://127.0.0.1:${port}`));
}
