<script setup lang="ts">
import { ref } from "vue";
import { useRouter } from "vue-router";
import { useAuth } from "../stores/auth";
import { perform } from "../api";
const auth = useAuth(),
  router = useRouter(),
  username = ref("student"),
  password = ref(""),
  loading = ref(false);
const demo = import.meta.env.DEV || import.meta.env.VITE_DEMO_MODE === "true";
async function submit() {
  if (!username.value || !password.value) return;
  loading.value = true;
  await perform(async () => {
    await auth.login(username.value, password.value);
    await router.replace("/");
  });
  loading.value = false;
}
</script>
<template>
  <div class="login-page">
    <section class="login-story">
      <div class="brand">
        <span class="brand-mark">席</span>
        <div>知席<span>CAMPUS RESOURCES</span></div>
      </div>
      <div class="login-message">
        <span class="eyebrow">留一席，给专注的你</span>
        <h1>好空间，<br />让想法发生。</h1>
        <p>
          从一张安静的自习座位，到一场灵感碰撞的活动。<br />预约、申请与维护，在这里有序连接。
        </p>
        <div class="illustration" aria-hidden="true">
          <div class="window"><i /><i /><i /></div>
          <div class="desk" />
          <div class="chair" />
          <div class="plant">♧</div>
          <div class="book" />
        </div>
      </div>
      <small>校园空间 · 共同珍惜</small>
    </section>
    <section class="login-form">
      <div class="login-card">
        <span class="eyebrow">WELCOME BACK</span>
        <h2>欢迎回到知席</h2>
        <p>登录你的校园资源工作台</p>
        <el-form label-position="top" @submit.prevent="submit"
          ><el-form-item label="账号"
            ><el-input
              v-model="username"
              placeholder="请输入账号"
              autocomplete="username"
              size="large" /></el-form-item
          ><el-form-item label="密码"
            ><el-input
              v-model="password"
              type="password"
              placeholder="请输入密码"
              show-password
              autocomplete="current-password"
              size="large"
              @keyup.enter="submit" /></el-form-item
          ><el-button
            type="primary"
            size="large"
            :loading="loading"
            class="full-width"
            @click="submit"
            >进入工作台 →</el-button
          ></el-form
        >
        <div v-if="demo" class="demo-box">
          <strong>本地演示账号</strong>
          <p>仅开发数据使用默认密码 Campus2026!</p>
          <div class="demo-accounts">
            <button
              v-for="item in [
                ['student', '学生'],
                ['approver1', '一级审批'],
                ['approver2', '二级审批'],
                ['dispatcher', '调度'],
                ['technician', '维修'],
                ['admin', '管理员'],
              ]"
              :key="item[0]"
              @click="
                username = item[0]!;
                password = 'Campus2026!';
              "
            >
              {{ item[1] }}
            </button>
          </div>
        </div>
        <small class="muted">请使用分配的校园资源账号登录。</small>
      </div>
    </section>
  </div>
</template>
