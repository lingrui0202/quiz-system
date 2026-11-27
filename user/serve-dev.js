// 本地开发用的极简服务器：静态文件 + /api 反向代理到 Java 后端。
// 部署到 Nginx 之后用不到它，这里只是让本地也能按"同源"方式跑。
//
//   node serve-dev.js            # http://localhost:5056
//   BACKEND=http://127.0.0.1:8081 PORT=5056 node serve-dev.js
const http = require('http')
const fs = require('fs')
const path = require('path')

const PORT = Number(process.env.PORT || 5056)
const BACKEND = process.env.BACKEND || 'http://127.0.0.1:8081'
const ROOT = __dirname

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.svg': 'image/svg+xml',
  '.ico': 'image/x-icon'
}

function proxy(req, res) {
  const target = new URL(req.url, BACKEND)
  const opts = {
    method: req.method,
    headers: Object.assign({}, req.headers, { host: target.host })
  }
  const upstream = http.request(target, opts, up => {
    res.writeHead(up.statusCode || 502, up.headers)
    up.pipe(res)
  })
  upstream.on('error', () => {
    res.writeHead(502, { 'Content-Type': 'application/json; charset=utf-8' })
    res.end(JSON.stringify({ code: 1, message: '后端没起来（' + BACKEND + '）', data: null }))
  })
  req.pipe(upstream)
}

const server = http.createServer((req, res) => {
  if (req.url.startsWith('/api/')) {
    return proxy(req, res)
  }

  const urlPath = decodeURIComponent(req.url.split('?')[0])
  let file = path.join(ROOT, urlPath === '/' ? 'login.html' : urlPath)

  // 防止目录穿越
  if (!file.startsWith(ROOT)) {
    res.writeHead(403)
    return res.end('forbidden')
  }

  fs.readFile(file, (err, buf) => {
    if (err) {
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' })
      return res.end('not found: ' + urlPath)
    }
    res.writeHead(200, { 'Content-Type': MIME[path.extname(file)] || 'application/octet-stream' })
    res.end(buf)
  })
})

server.listen(PORT, '127.0.0.1', () => {
  console.log(`quiz-user dev server: http://localhost:${PORT}  (api -> ${BACKEND})`)
})
