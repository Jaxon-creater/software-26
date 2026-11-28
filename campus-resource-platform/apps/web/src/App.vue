<script setup lang="ts">
import { computed, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { useAuth } from "./stores/auth";
const auth = useAuth(),
  route = useRoute(),
  router = useRouter(),
  open = ref(false);
const navigation = computed(() => [
  { path: "/", text: "工作台", symbol: "◈" },
  ...(auth.can("seat:read")
    ? [{ path: "/seats", text: "找个好座位", symbol: "▦" }]
    : []),
  { path: "/reservations", text: "我的预约", symbol: "▤" },
  { path: "/applications", text: "整教室申请", symbol: "▧" },
  { path: "/repairs", text: "报修与维修", symbol: "◇" },
  { path: "/notifications", text: "消息中心", symbol: "◌" },
]);
const admin = computed(() =>
  [
    { path: "/admin/resources", text: "空间与座位", p: "room:manage" },
    { path: "/admin/users", text: "用户管理", p: "user:manage" },
    { path: "/admin/roles", text: "角色与权限", p: "role:manage" },
    { path: "/admin/policy", text: "管理策略", p: "config:manage" },
    { path: "/admin/stats", text: "运营统计", p: "stats:read" },
    { path: "/admin/audit", text: "审计与状态追溯", p: "audit:read" },
    { path: "/admin/checkin", text: "教室签到屏", p: "checkin:display" },
  ].filter((x) => auth.can(x.p)),
);
async function logout() {
  try {
    await auth.logout();
  } finally {
    await router.replace("/login");
  }
}
</script>
<template>
  <router-view v-if="route.path === '/login'" />
  <div v-else class="shell">
    <div v-if="open" class="scrim" @click="open = false" />
    <aside class="sidebar" :class="{ visible: open }">
      <router-link to="/" class="brand"
        ><span class="brand-mark">席</span>
        <div>知席<span>CAMPUS RESOURCES</span></div></router-link
      >
      <div class="nav-caption">校园服务</div>
      <nav>
        <router-link
          v-for="item in navigation"
          :key="item.path"
          :to="item.path"
          :class="{ active: route.path === item.path }"
          @click="open = false"
          ><span aria-hidden="true">{{ item.symbol }}</span
          >{{ item.text }}</router-link
        >
      </nav>
      <template v-if="admin.length"
        ><div class="nav-caption">管理与运营</div>
        <nav>
          <router-link
            v-for="item in admin"
            :key="item.path"
            :to="item.path"
            :class="{ active: route.path === item.path }"
            @click="open = false"
            ><span aria-hidden="true">·</span>{{ item.text }}</router-link
          >
        </nav></template
      >
      <div class="sidebar-note">
        让校园里的每一处空间<br />都被好好使用。<small
          >自习 · 活动 · 维护</small
        >
      </div>
    </aside>
    <div class="workspace">
      <header class="topbar">
        <button
          class="mobile-toggle"
          @click="open = !open"
          aria-label="切换导航"
        >
          ☰</button
        ><span class="breadcrumb"
          >校园资源服务平台 <span>/</span>
          <strong>{{
            [...navigation, ...admin].find((x) => x.path === route.path)
              ?.text || "工作台"
          }}</strong></span
        >
        <div class="account">
          <span class="avatar">{{ auth.user?.name?.slice(0, 1) }}</span>
          <div>
            {{ auth.user?.name }}<small>{{ auth.user?.department }}</small>
          </div>
          <el-button text @click="logout">退出</el-button>
        </div>
      </header>
      <main><router-view /></main>
      <footer>知席 Campus · 共建有序校园空间</footer>
    </div>
  </div>
</template>
