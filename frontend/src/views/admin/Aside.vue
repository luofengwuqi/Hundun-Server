<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()

defineProps({ items: { type: Array, required: true } })
const activeIndex = defineModel({ type: Number, required: true })

const who = computed(() => auth.user?.username || '旅人')

const handleHome = () => router.push('/')

async function handleLogout() {
  if (auth.loggingOut) return
  await auth.logout()
  router.replace('/login')
}
</script>

<template>
  <div class="sidebar">
    <div class="logo-box">
      <img src="../../assets/img/admin/logo-admin.png" alt="" width="960" height="242" decoding="async">
    </div>
    <el-divider />
    <nav class="choose" aria-label="管理菜单">
      <button
        v-for="(item, index) in items"
        :key="item"
        type="button"
        class="choose-item"
        :class="{ active: activeIndex === index }"
        :aria-current="activeIndex === index ? 'true' : undefined"
        @click="activeIndex = index"
      >
        {{ item }}
      </button>
    </nav>
    <div class="footer">
      <el-divider />
      <p>Ciallo～(∠・ω&lt; )⌒★ <span>{{ who }}</span> sama</p>
      <div class="footer-actions">
        <button type="button" class="btn btn-primary footer-btn" @click="handleHome">回到门厅</button>
        <button type="button" class="btn btn-primary footer-btn" :disabled="auth.loggingOut" @click="handleLogout">
          {{ auth.loggingOut ? '正在退出…' : '退出登录' }}
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped lang="less">
  .sidebar {
    display: flex;
    flex-direction: column;
    min-height: 100%;
  }
  .logo-box{
    margin: var(--sp-4) auto 0;
    img{
      width: 100%;
      height: auto;
      object-fit: contain;
    }
  }
  .choose{
    display: grid;
    gap: var(--sp-3);
    padding: 0 8%;
    .choose-item{
      position: relative;
      padding: 10px 8px;
      border-radius: var(--r-ctl);
      min-height: var(--touch-target);

      background: linear-gradient(135deg, #fff5eb 0%, #ffe8d0 100%);
      border: none;
      box-shadow: 0 2px 8px rgba(255, 167, 103, 0.15);

      color: #5A4A42;
      font-weight: 600;
      font-size: 15px;
      text-align: center;
      line-height: 1.5;

      cursor: pointer;
      transition: all 0.3s cubic-bezier(0.4, 0, 0.2, 1);
      overflow: hidden;

      &::before {
        content: '';
        position: absolute;
        top: 0;
        left: -100%;
        width: 100%;
        height: 100%;
        background: linear-gradient(90deg, transparent, rgba(255, 255, 255, 0.6), transparent);
        transition: left 0.5s;
      }

      &:hover {
        transform: translateY(-2px) scale(1.02);
        box-shadow: 0 6px 16px rgba(255, 167, 103, 0.3);
        background: linear-gradient(135deg, #ffe8d0 0%, #ffd9b3 100%);

        &::before {
          left: 100%;
        }
      }

      &.active {
        background: linear-gradient(135deg, #C3272B 0%, #B91F24 100%);
        box-shadow: 0 4px 16px rgba(195, 39, 43, 0.45);
        color: #ffffff;
        font-weight: 700;
        transform: scale(1.05);

        &::before {
          background: linear-gradient(90deg, transparent, rgba(255, 255, 255, 0.3), transparent);
        }

        &:hover {
          transform: translateY(-3px) scale(1.05);
          box-shadow: 0 8px 24px rgba(195, 39, 43, 0.6);
          background: linear-gradient(135deg, #D63A3F 0%, #C3272B 100%);
        }

        &:active {
          transform: translateY(0) scale(1.02);
        }
      }

      &:active {
        transform: translateY(0) scale(0.98);
      }
    }
  }
  .footer{
    margin-top: auto;
    padding: 0 8% var(--sp-4);
    text-align: center;
    overflow-wrap: anywhere;
    span{
      color: #5A4A42;
      font-weight: 600;
    }
    .footer-actions {
      display: grid;
      grid-template-columns: repeat(2, minmax(0, 1fr));
      gap: var(--sp-2);
      margin-top: var(--sp-2);
    }
    .footer-btn {
      padding-inline: var(--sp-1);
      border-radius: var(--r-pill);
    }
  }
  @media (max-width: 899px) {
    .sidebar {
      gap: var(--sp-2);
      padding: var(--sp-2);
    }
    .sidebar :deep(.el-divider) {
      display: none;
    }
    .logo-box {
      display: none;
    }
    .choose {
      display: flex;
      gap: var(--sp-2);
      padding: 2px 2px var(--sp-1);
      overflow-x: auto;
      overscroll-behavior-x: contain;
      -webkit-overflow-scrolling: touch;
      scrollbar-width: none;

      &::-webkit-scrollbar {
        display: none;
      }

      .choose-item {
        flex: 0 0 auto;
        min-height: var(--touch-target);
        padding: 0 var(--sp-3);
        white-space: nowrap;
        font-size: 14px;
        transform: none !important;

        &:hover,
        &.active,
        &.active:hover {
          transform: none !important;
        }
      }
    }
    .footer {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: var(--sp-2);
      margin-top: 0;
      padding: 0;
      text-align: left;

      p {
        min-width: 0;
        overflow: hidden;
        font-size: 12px;
        text-overflow: ellipsis;
        white-space: nowrap;
      }

      .footer-actions {
        flex: none;
        grid-template-columns: repeat(2, auto);
        margin-top: 0;
      }

      .footer-btn {
        min-height: var(--touch-target);
        padding: 0 var(--sp-3);
        font-size: 12px;
        white-space: nowrap;
      }
    }
  }
</style>
