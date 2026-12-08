<template>
  <!-- pinned-chapters（taste-skill 发到的 moment）：桌面端整段钉住两屏，三步依次展开、右侧同一画框换图；
       平板、手机、减少动态时自动退回"一步一行"的静态排法，由 moment.css 负责 -->
  <section class="section chapters" data-moment="pinned-chapters" style="--h: 2" aria-labelledby="chapters-h">
    <div class="mo-pc__grid">
      <div class="mo-pc__text">
        <h2 id="chapters-h" class="chapters__title display">怎么进门</h2>
        <ol class="mo-pc__steps">
          <li class="mo-pc__step">
            <h3>登录，领到身份</h3>
            <p>用户名加密码登录。注册时填的邀请码决定你是谁，一个人可以同时有几种身份。</p>
            <figure class="mo-pc__visual mo-pc__visual--lit">
              <div class="win" aria-hidden="true">
                <span class="win__bar"><i></i><i></i><i></i><span>登录</span></span>
                <span class="win__row"><span class="win__lbl">用户名</span><span class="win__field">{{ username }}</span></span>
                <span class="win__row"><span class="win__lbl">密码</span><span class="win__field">••••••••</span></span>
                <span class="win__btn">登录</span>
                <span class="win__ids"><span class="pill pill-id-ADMIN">管理员</span><span class="pill pill-id-ENGINEER">工程师</span></span>
              </div>
            </figure>
          </li>
          <li class="mo-pc__step">
            <h3>后端按身份判定</h3>
            <p>每次点一扇门，后端都按你当下的身份和个人授权实时判定：能进就给地址，不能进就回 403，列表随即刷新。</p>
            <figure class="mo-pc__visual mo-pc__visual--lit">
              <div class="win" aria-hidden="true">
                <span class="win__bar"><i></i><i></i><i></i><span>GET /services/S1/entry</span></span>
                <span class="win__kv"><span>身份</span><b class="ok">ADMIN ✓</b></span>
                <span class="win__kv"><span>个人授权</span><b class="ok">已授予 ✓</b></span>
                <span class="win__kv"><span>结果</span><b class="ok">200 · 返回入口地址</b></span>
                <span class="win__kv win__kv--dim"><span>换一个游客身份</span><b class="no">403 · 不可见</b></span>
              </div>
            </figure>
          </li>
          <li class="mo-pc__step">
            <h3>推门进入</h3>
            <p>站内页面直接跳转，站外服务在新标签打开。筹备中和离线的门会告诉你原因，不会让你扑空。</p>
            <figure class="mo-pc__visual mo-pc__visual--lit">
              <div class="win" aria-hidden="true">
                <span class="win__bar"><i></i><i></i><i></i><span>Uptime Kuma · 服务器性能检测</span></span>
                <span class="win__door"><span class="mono">S1</span><strong>Uptime Kuma</strong><span class="win__go">新标签打开 →</span></span>
                <span class="win__door win__door--dim"><span class="mono">A2</span><strong>用户管理</strong><span class="win__go">/admin · 站内跳转 →</span></span>
              </div>
            </figure>
          </li>
        </ol>
      </div>
      <div class="mo-pc__visuals frame" aria-hidden="true"></div>
    </div>
  </section>
</template>

<script setup>
// 没有自己的脚本：moment.js 由 HomeView 在页面渲染后统一挂载；这里只收登录名给示意窗口用
defineProps({
  username: { type: String, default: '' },
})
</script>

<style scoped>
.chapters {
  padding: 0;
}

/* 这一段的栅格本身就是版心（moment 的选择器要求它是 section 的直接子元素） */
.chapters > .mo-pc__grid {
  width: min(100% - 2 * var(--pad), var(--container));
  margin-inline: auto;
  padding: var(--sp-12) 0;
  box-sizing: border-box;
}

.chapters__title {
  font-size: clamp(32px, 3.2vw, 44px);
  line-height: 1.1;
}

/* ---------- 画框里的"窗口"：真实界面的简笔，颜色全部来自 token ---------- */
.mo-pc__visual.mo-pc__visual--lit {
  background: var(--c-bg);
  border: 1px solid var(--c-border);
}

.win {
  width: min(440px, 100%);
  display: grid;
  gap: 10px;
  padding: 18px 20px;
  border-radius: var(--r-card);
  background: var(--c-card);
  border: 1px solid var(--c-border);
  box-shadow: var(--shadow-card);
  font-size: 14px;
  line-height: 1.4;
  text-align: left;
}

.win__bar {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: var(--c-text-3);
}

.win__bar i {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--c-border);
}

.win__bar span {
  margin-left: 8px;
  font-family: var(--font-mono);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.win__row {
  display: grid;
  grid-template-columns: 52px 1fr;
  align-items: center;
  gap: 10px;
}

.win__lbl {
  font-size: 13px;
  color: var(--c-text-2);
}

.win__field {
  min-height: 38px;
  display: flex;
  align-items: center;
  padding: 0 12px;
  border: 1px solid var(--c-border);
  border-radius: var(--r-ctl);
  background: #fff;
  font-weight: 500;
}

.win__btn {
  justify-self: end;
  padding: 8px 18px;
  border-radius: var(--r-ctl);
  background: var(--c-primary);
  color: #fff;
  font-weight: 500;
}

.win__ids {
  display: flex;
  gap: 6px;
  padding-top: 6px;
  border-top: 1px dashed var(--c-border);
}

.win__kv {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding-top: 8px;
  border-top: 1px solid var(--c-border);
  color: var(--c-text-2);
}

.win__kv:first-of-type {
  border-top: 0;
  padding-top: 0;
}

.win__kv b {
  font-weight: 500;
  color: var(--c-text);
  font-family: var(--font-mono);
  font-size: 13px;
}

.win__kv b.ok {
  color: var(--c-success);
}

.win__kv b.no {
  color: var(--c-warn);
}

.win__kv--dim {
  opacity: 0.7;
}

.win__door {
  display: grid;
  grid-template-columns: auto 1fr auto;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: var(--r-ctl);
  background: var(--c-primary-soft);
}

.win__door strong {
  font-weight: 600;
}

.win__door .mono {
  color: var(--c-primary);
  font-weight: 700;
}

.win__door--dim {
  background: transparent;
  border: 1px solid var(--c-border);
  opacity: 0.8;
}

.win__go {
  font-size: 13px;
  color: var(--c-text-2);
}

/* 桌面钉住时：文字 5 栏、画框 7 栏，画框更高，整屏更满 */
.chapters.is-live > .mo-pc__grid {
  grid-template-columns: minmax(0, 5fr) minmax(0, 7fr);
}

.chapters.is-live .mo-pc__visuals {
  aspect-ratio: 4 / 3;
}

.chapters.is-live .win {
  width: min(520px, 100%);
  font-size: 15px;
}

/* 手机：窗口满宽、留白收紧 */
@media (max-width: 639px) {
  .chapters > .mo-pc__grid {
    padding: var(--sp-8) 0;
  }

  .win {
    padding: 14px;
  }
}
</style>
