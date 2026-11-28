<script setup lang="ts">
import { ref, onMounted } from "vue";
import { api, perform } from "../api";
import type { Notice } from "../types";
import { formatTime } from "../utils";
const rows = ref<Notice[]>([]);
async function load() {
  rows.value = await api.get("/api/notifications");
}
async function read(n: Notice) {
  await perform(async () => {
    await api.post(`/api/notifications/${n.id}/read`);
    await load();
  });
}
onMounted(() => perform(load));
</script>
<template>
  <div class="page-heading">
    <div>
      <span class="eyebrow">STAY IN THE LOOP</span>
      <h1>消息中心</h1>
      <p>预约提醒、审批进度与维修结果，及时掌握。</p>
    </div>
    <el-button @click="perform(load)">刷新消息</el-button>
  </div>
  <section class="panel">
    <el-empty v-if="!rows.length" description="暂时没有消息" />
    <article
      v-for="n in rows"
      :key="n.id"
      class="message-item"
      :class="{ unread: !n.readAt }"
    >
      <span class="message-icon">◌</span>
      <div>
        <div class="section-title">
          <h3>{{ n.title }}</h3>
          <small class="muted">{{ formatTime(n.createdAt) }}</small>
        </div>
        <p>{{ n.message }}</p>
        <small class="muted"
          >邮件：{{
            n.mailStatus === "SENT"
              ? "已发送"
              : n.mailStatus === "FAILED"
                ? "发送失败，系统将重试"
                : "待发送（取决于邮件通道配置）"
          }}</small
        >
      </div>
      <el-button v-if="!n.readAt" text @click="read(n)">标为已读</el-button
      ><small v-else class="muted">已读</small>
    </article>
  </section>
</template>
