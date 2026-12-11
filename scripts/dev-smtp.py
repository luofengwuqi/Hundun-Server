"""极简调试 SMTP：只为本地验证"邮箱验证码登录"，不做投递，收到的信写到 /tmp/mail.log。

用法：
  python3 scripts/dev-smtp.py &
  MAIL_ENABLED=true MAIL_SMTP_HOST=127.0.0.1 MAIL_SMTP_PORT=2525 \
  MAIL_SMTP_AUTH=false MAIL_SMTP_STARTTLS=false MAIL_USERNAME=dev@hundun.local \
  mvn ... spring-boot:run      # 后端带这几个变量启动
  tail -f /tmp/mail.log        # 看收到的验证码

生产环境不要用它：真实投递要配 MAIL_SMTP_HOST/PORT/USERNAME/AUTH_CODE（见 docs/RUNBOOK.md）。
"""
import socketserver

LOG = '/tmp/mail.log'


class Handler(socketserver.StreamRequestHandler):
    def reply(self, text):
        self.wfile.write((text + "\r\n").encode())
        self.wfile.flush()

    def handle(self):
        self.reply("220 localhost debug smtp")
        buf = []
        in_data = False
        while True:
            line = self.rfile.readline()
            if not line:
                break
            text = line.decode("utf-8", "replace").rstrip("\r\n")
            if in_data:
                if text == ".":
                    in_data = False
                    with open(LOG, "a", encoding="utf-8") as f:
                        f.write("=== MAIL ===\n" + "\n".join(buf) + "\n")
                    buf = []
                    self.reply("250 queued")
                else:
                    buf.append(text)
                continue

            upper = text.upper()
            if upper.startswith("EHLO") or upper.startswith("HELO"):
                self.reply("250-localhost")
                self.reply("250 8BITMIME")
            elif upper.startswith("MAIL FROM") or upper.startswith("RCPT TO"):
                self.reply("250 ok")
            elif upper == "DATA":
                in_data = True
                self.reply("354 end with .")
            elif upper == "QUIT":
                self.reply("221 bye")
                break
            elif upper.startswith("RSET") or upper.startswith("NOOP"):
                self.reply("250 ok")
            else:
                self.reply("250 ok")


class Server(socketserver.ThreadingTCPServer):
    allow_reuse_address = True


if __name__ == "__main__":
    with Server(("127.0.0.1", 2525), Handler) as server:
        server.serve_forever()
