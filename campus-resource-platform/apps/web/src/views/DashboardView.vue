<script setup lang="ts">
import { ref, onMounted } from "vue";
import { useAuth } from "../stores/auth";
import { api, perform } from "../api";
import type { RoomApplication, RepairTicket, Notice } from "../types";
import { formatTime } from "../utils";
const auth = useAuth(),
  summary = ref({ reservations: 0, active: 0, violations: 0 }),
  applications = ref<RoomApplication[]>([]),
  tickets = ref<RepairTicket[]>([]),
  notices = ref<Notice[]>([]);
onMounted(() =>
  perform(async () => {
    [summary.value, applications.value, tickets.value, notices.value] =
      await Promise.all([
        api.get<{ reservations: number; active: number; violations: number }>(
          "/api/m1/dashboard",
        ),
        api.get<RoomApplication[]>("/api/m2/applications"),
        api.get<RepairTicket[]>("/api/m3/tickets"),
        api.get<Notice[]>("/api/notifications"),
      ]);
  }),
);
</script>
<template>
  <div class="page-heading">
    <div>
      <span class="eyebrow">YOUR CAMPUS, CONNECTED</span>
      <h1>你好，{{ auth.user?.name }}。</h1>
      <p>今天，也为专注与灵感留一点空间。</p>
    </div>
    <span class="date-pill">{{
      new Date().toLocaleDateString("zh-CN", {
        month: "long",
        day: "numeric",
        weekday: "long",
      })
    }}</span>
  </div>
  <section class="welcome-banner">
    <div>
      <span class="eyebrow">从这里开始</span>
      <h2>找到适合自己的<br />一方小天地。</h2>
      <p>按时间、教室与插座筛选，自习计划轻松安排。</p>
      <router-link v-if="auth.can('seat:read')" to="/seats" class="action-link"
        >去找座位 <span>↗</span></router-link
      >
    </div>
    <div class="banner-art" aria-hidden="true">
      <span class="orbit" />
      <div class="seat-tile">▦<small>STUDY SPACE</small></div>
      <div class="floating-note">专注，从一席开始</div>
    </div>
  </section>
  <div class="metric-grid">
    <div class="metric">
      <span>我的预约</span><strong>{{ summary.reservations }}</strong
      ><small>全部历史预约</small>
    </div>
    <div class="metric">
      <span>进行中的预约</span><strong>{{ summary.active }}</strong
      ><small>待签到或正在使用</small>
    </div>
    <div class="metric">
      <span>可见教室申请</span><strong>{{ applications.length }}</strong
      ><small>根据你的权限范围</small>
    </div>
    <div class="metric">
      <span>未签到违约</span><strong>{{ summary.violations }}</strong
      ><small>请按时到场签到</small>
    </div>
  </div>
  <div class="two-columns">
    <section class="panel">
      <div class="section-title">
        <h3>常用服务</h3>
        <span class="muted">QUICK ACCESS</span>
      </div>
      <div class="quick-links">
        <router-link to="/reservations"
          ><b>▤</b>
          <div>查看我的预约<small>签到、取消与历史复用</small></div>
          <span>→</span></router-link
        ><router-link to="/applications"
          ><b>▧</b>
          <div>整教室申请<small>活动空间与审批进度</small></div>
          <span>→</span></router-link
        ><router-link to="/repairs"
          ><b>◇</b>
          <div>
            报修与维修<small>{{ tickets.length }} 条可见工单</small>
          </div>
          <span>→</span></router-link
        >
      </div>
    </section>
    <section class="panel">
      <div class="section-title">
        <h3>最近消息</h3>
        <router-link to="/notifications">查看全部 →</router-link>
      </div>
      <el-empty
        v-if="!notices.length"
        description="暂无消息"
        :image-size="70"
      />
      <div v-for="n in notices.slice(0, 4)" :key="n.id" class="notice-line">
        <span class="notice-dot" />
        <div>
          <strong>{{ n.title }}</strong>
          <p>{{ n.message }}</p>
          <small>{{ formatTime(n.createdAt) }}</small>
        </div>
      </div>
    </section>
  </div>
</template>
