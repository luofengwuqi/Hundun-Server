<script setup>
import { onMounted, ref } from 'vue'
import LogoLoop from '@/components/LogoLoop.vue'
import { getAbout } from '@/api/about'

// 写死常量作为接口失败 / 空数据 / 字段缺失时的兜底，保证公开屏永不白屏
const socials = ref([
  { src: '/logos/github.svg', alt: 'GitHub', title: 'GitHub', href: 'https://github.com/luofengwuqi' },
  { src: '/logos/gitee.svg', alt: 'Gitee', title: 'Gitee', href: 'https://gitee.com/luofengwuqi' },
  {
    src: '/logos/bilibili.svg',
    alt: 'bilibili',
    title: 'bilibili',
    href: 'https://space.bilibili.com/621178064',
  },
])

const stack = [
  { src: '/logos/java.svg', alt: 'Java' },
  { src: '/logos/spring.svg', alt: 'Spring Boot' },
  { src: '/logos/mysql.svg', alt: 'MySQL' },
  { src: '/logos/redis.svg', alt: 'Redis' },
  { src: '/logos/vue.svg', alt: 'Vue 3' },
  { src: '/logos/electron.svg', alt: 'Electron' },
  { src: '/logos/docker.svg', alt: 'Docker' },
  { src: '/logos/git.svg', alt: 'Git' },
]

const works = ref([
  {
    name: 'Hundun Bone',
    tag: '手写',
    href: 'https://github.com/luofengwuqi/Hundun-Bone',
    desc: '后台管理系统骨架。Spring Boot + MyBatis + MySQL + Redis + JWT，文件走 OSS，邮件走 SMTP。设计上想兼顾两件事：让用户尽量自由，也别让程序太脆弱',
  },
  {
    name: 'Hundun Desktop',
    tag: 'Electron 28 + Vue 3',
    href: 'https://github.com/luofengwuqi/Hundun-Desktop',
    desc: '复古像素风桌面工具，母程序 + 卡带式子程序，功能做成卡带，插上就用',
  },
  {
    name: 'Hundun Server',
    tag: '',
    href: 'https://github.com/luofengwuqi/Hundun-Server',
    // 描述待定：先留空，模板里 v-if 会跳过空描述
    desc: '',
  },
  {
    name: '拾物馆',
    tag: '团队 5 人 · 我负责后端',
    href: 'https://github.com/kumu314/Museum-of-Old-Objects-and-Memories',
    desc: '把旧物做成可以分享的线上纪念展。上传照片与讲述，生成 3D 模型和展签草稿，确认后发布成一条需登录的参观链接。Next.js 16 + TypeScript + PostgreSQL 18',
  },
])

const honors = ref([
  { year: '2026', text: '「挑战杯」河南省大学生创业计划竞赛 · 金奖（团队）' },
  { year: '2026', text: 'WaytoAGI 1024 超能 Coding 周末 · 优秀作品奖｜作品《拾物馆》，两天从想法做到能跑' },
])

/**
 * 接口数据 → 页面渲染形状。逐项检查必需字段，任何一项缺失就整组回退到写死常量。
 * 图标 src 直接用接口的 icon_url，不做额外转换。
 */
function useRemoteData(data) {
  if (!data || typeof data !== 'object') return false
  const nextHonors = Array.isArray(data.honors) ? data.honors : null
  const nextWorks = Array.isArray(data.works) ? data.works : null
  const nextSocials = Array.isArray(data.socials) ? data.socials : null
  if (!nextHonors || !nextWorks || !nextSocials) return false

  const goodHonors = nextHonors.every((h) => h && typeof h.year === 'string' && typeof h.text === 'string')
  const goodWorks = nextWorks.every((w) => w && typeof w.name === 'string' && typeof w.href === 'string'
    && (w.tag == null || typeof w.tag === 'string') && (w.description == null || typeof w.description === 'string'))
  const goodSocials = nextSocials.every((s) => s && typeof s.title === 'string' && typeof s.alt === 'string'
    && typeof s.iconUrl === 'string' && typeof s.href === 'string')

  if (!goodHonors || !goodWorks || !goodSocials) return false

  // 空数组也算「返回空」，保留兜底数据，不显示空白区块
  if (!nextHonors.length || !nextWorks.length || !nextSocials.length) return false

  honors.value = nextHonors.map((h) => ({ year: h.year, text: h.text }))
  works.value = nextWorks.map((w) => ({
    name: w.name,
    tag: w.tag || '',
    href: w.href,
    desc: w.description || '',
  }))
  socials.value = nextSocials.map((s) => ({
    src: s.iconUrl,
    alt: s.alt,
    title: s.title,
    href: s.href,
  }))
  return true
}

onMounted(async () => {
  try {
    useRemoteData(await getAbout())
  } catch {
    // 接口失败时静默保留写死常量
  }
})
</script>

<template>
  <div class="pane" data-scroll>
    <div class="about">
      <header class="head">
        <span class="rule" aria-hidden="true"></span>
        <p class="eyebrow">关于作者</p>
        <h2 class="name">芜柒</h2>
        <p class="lede">音乐区最失败的程序媛</p>
      </header>

      <div class="cols">
        <!-- 左列：荣誉、联系、工具，像书页的页边栏 -->
        <div class="col col--side">
          <section class="block">
            <h3 class="block__h">荣誉</h3>
            <ul class="honors">
              <li v-for="item in honors" :key="item.text" class="honors__li">
                <span class="honors__year mono">{{ item.year }}</span>
                <span class="honors__text">{{ item.text }}</span>
              </li>
            </ul>
          </section>

          <section class="block">
            <h3 class="block__h">在别处找到我</h3>
            <ul class="socials">
              <li v-for="item in socials" :key="item.alt" class="socials__li">
                <a
                  class="socials__a"
                  :href="item.href"
                  target="_blank"
                  rel="noopener noreferrer"
                  :title="item.title"
                  :aria-label="item.title"
                >
                  <img :src="item.src" :alt="item.alt" loading="lazy" />
                </a>
              </li>
            </ul>
          </section>

          <section class="block">
            <h3 class="block__h">手上的工具</h3>
            <LogoLoop :items="stack" :height="22" :gap="36" :duration="34" :fade="0.1" aria-label="技术栈" />
          </section>
        </div>

        <!-- 右列：作品，占主要阅读区 -->
        <section class="col col--main">
          <h3 class="block__h">做过的事</h3>
          <ul class="works">
            <li v-for="item in works" :key="item.name" class="works__li">
              <a
                class="works__link"
                :href="item.href"
                target="_blank"
                rel="noopener noreferrer"
                :aria-label="`${item.name}，在 GitHub 上打开`"
              >
                <p class="works__line">
                  <span class="works__name">{{ item.name }}</span>
                  <span v-if="item.tag" class="works__tag mono">{{ item.tag }}</span>
                  <span class="works__go mono" aria-hidden="true">↗</span>
                </p>
                <p v-if="item.desc" class="works__desc">{{ item.desc }}</p>
              </a>
            </li>
          </ul>
        </section>
      </div>

      <p class="closing">这些项目由我起意、我定架构，AI 帮着把代码铺开。慢，但都跑得起来。</p>
    </div>
  </div>
</template>

<style scoped>
/* 屏内滚动：内容高于一屏，但整屏翻页的手势仍要能接上 */
.pane {
  position: relative;
  z-index: 1;
  height: 100%;
  overflow-y: auto;
  overscroll-behavior: contain;
  scrollbar-width: thin;
  scrollbar-color: rgba(62, 46, 34, 0.2) transparent;
  touch-action: pan-y;
}

.pane::-webkit-scrollbar {
  width: 5px;
}

.pane::-webkit-scrollbar-thumb {
  background: rgba(62, 46, 34, 0.18);
  border-radius: 3px;
}

.about {
  display: grid;
  align-content: center;
  min-height: 100%;
  gap: clamp(16px, 2.4vh, 26px);
  max-width: min(1160px, 100%);
  padding: 2.2vh 0 4vh;
}

.head {
  display: grid;
  gap: 10px;
  justify-items: start;
}

.rule {
  display: block;
  width: clamp(60px, 9vw, 120px);
  height: 1px;
  margin: 0;
  background: rgba(62, 46, 34, 0.22);
}

.eyebrow {
  margin: 0;
  font-size: 11px;
  letter-spacing: 0.28em;
  color: rgba(62, 46, 34, 0.48);
}

.name {
  margin: 0;
  font-size: clamp(30px, 3.4vw, 54px);
  font-weight: 300;
  letter-spacing: 0.14em;
  line-height: 1.2;
}

.lede {
  max-width: 46ch;
  margin: 0;
  font-size: clamp(14px, 1.1vw, 16px);
  font-weight: 300;
  line-height: 1.85;
  letter-spacing: 0.06em;
  color: rgba(62, 46, 34, 0.8);
}

.lede--thin {
  color: rgba(62, 46, 34, 0.6);
}

.block {
  display: grid;
  gap: 14px;
  align-content: start;
}

.block__h {
  margin: 0;
  padding-bottom: 10px;
  border-bottom: 1px solid rgba(62, 46, 34, 0.14);
  font-size: 11px;
  font-weight: 400;
  letter-spacing: 0.3em;
  color: rgba(62, 46, 34, 0.54);
}

/* 两列：右侧作品占主要阅读区，左侧当页边栏，用中缝分开 */
.cols {
  display: grid;
  grid-template-columns: minmax(0, 0.78fr) minmax(0, 1.22fr);
  gap: clamp(26px, 3.4vw, 54px);
  align-items: stretch;
}

.col {
  display: grid;
  align-content: start;
}

.col--side {
  height: 100%;
  align-content: space-between;
  gap: clamp(20px, 3.2vh, 34px);
}

.col--main {
  gap: 14px;
  padding-left: clamp(24px, 3vw, 44px);
  border-left: 1px solid rgba(62, 46, 34, 0.09);
}

/* 作品单列：右列够宽，一句话两行内读完 */
.works {
  display: grid;
  margin: 0;
  padding: 0;
  list-style: none;
}

/* 整条都能点：名字、说明、箭头都在同一个链接里 */
.works__link {
  display: grid;
  gap: 5px;
  align-content: start;
  padding: 13px 0;
  border-top: 1px solid rgba(62, 46, 34, 0.07);
  color: inherit;
  text-decoration: none;
  transition: border-color 240ms ease, background-color 240ms ease;
}

/* 第一条紧贴「做过的事」的下边线，再来一条就成双线了 */
.works__li:first-child .works__link {
  padding-top: 0;
  border-top: 0;
}

.works__link:hover,
.works__link:focus-visible {
  border-top-color: rgba(62, 46, 34, 0.24);
  outline: none;
}

.works__link:focus-visible .works__name {
  text-decoration: underline;
  text-underline-offset: 6px;
}

.works__link:hover .works__name,
.works__link:focus-visible .works__name {
  text-decoration: underline;
  text-underline-offset: 6px;
}

.works__go {
  font-size: 11px;
  color: rgba(62, 46, 34, 0.3);
  opacity: 0;
  transform: translate(-4px, 2px);
  transition: opacity 240ms ease, transform 240ms ease;
}

.works__link:hover .works__go,
.works__link:focus-visible .works__go {
  opacity: 1;
  transform: translate(0, 0);
}

.works__line {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: 10px;
  margin: 0;
}

.works__name {
  font-size: clamp(16px, 1.3vw, 19px);
  letter-spacing: 0.1em;
  color: rgba(62, 46, 34, 0.92);
}

.works__tag {
  font-size: 10px;
  letter-spacing: 0.04em;
  color: rgba(62, 46, 34, 0.4);
}

.works__desc {
  margin: 0;
  /* 用栏宽当行宽：ch 在中文下算得过窄，会把句子挤成一条竖柱 */
  max-width: none;
  font-size: 13px;
  font-weight: 300;
  line-height: 1.85;
  letter-spacing: 0.03em;
  color: rgba(62, 46, 34, 0.68);
}

.honors {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
}

.honors__li {
  display: grid;
  grid-template-columns: 44px minmax(0, 1fr);
  gap: 10px;
  align-items: baseline;
  padding: 9px 0;
  border-top: 1px solid rgba(62, 46, 34, 0.07);
}

.honors__li:first-child {
  padding-top: 0;
  border-top: 0;
}

.honors__year {
  font-size: 10px;
  color: rgba(62, 46, 34, 0.34);
}

.honors__text {
  font-size: 13px;
  font-weight: 300;
  line-height: 1.7;
  letter-spacing: 0.03em;
  color: rgba(62, 46, 34, 0.72);
}

/* 三个链接不做滚动：只有三个，滚起来像在转圈 */
.socials {
  display: flex;
  align-items: center;
  gap: clamp(16px, 2vw, 28px);
  margin: 0;
  padding: 0;
  list-style: none;
}

.socials__a {
  display: grid;
  place-items: center;
  width: 48px;
  height: 48px;
  border: 1px solid rgba(62, 46, 34, 0.12);
  border-radius: 50%;
  text-decoration: none;
  transition:
    border-color 0.3s ease,
    background-color 0.3s ease;
}

.socials__a img {
  width: 24px;
  height: 24px;
  opacity: 0.55;
  transition: opacity 0.3s ease;
}

.socials__a:hover,
.socials__a:focus-visible {
  border-color: rgba(62, 46, 34, 0.32);
  background: rgba(62, 46, 34, 0.03);
}

.socials__a:hover img,
.socials__a:focus-visible img {
  opacity: 0.95;
}

.closing {
  margin: 0;
  padding-top: 8px;
  font-size: 12.5px;
  font-weight: 300;
  letter-spacing: 0.14em;
  color: rgba(62, 46, 34, 0.48);
}

@media (max-width: 900px) {
  /* 窄屏落成一列：先看作品，再看荣誉与联系方式 */
  .cols {
    grid-template-columns: minmax(0, 1fr);
    gap: 26px;
  }

  .col--main {
    order: -1;
    padding-left: 0;
    border-left: 0;
  }

  .works__desc {
    max-width: 100%;
  }
}
</style>
