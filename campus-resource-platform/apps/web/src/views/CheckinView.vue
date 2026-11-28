<script setup lang="ts">
import { ref, onMounted, onUnmounted } from "vue";
import { api, perform } from "../api";
import type { Room } from "../types";
const rooms = ref<Room[]>([]),
  roomId = ref<number>(),
  code = ref("------"),
  date = ref("");
let timer: ReturnType<typeof setInterval>;
async function load() {
  if (!roomId.value) return;
  const data = await api.get<{ code: string; date: string }>(
    `/api/m1/check-in-code?roomId=${roomId.value}`,
  );
  code.value = data.code;
  date.value = data.date;
}
onMounted(() =>
  perform(async () => {
    rooms.value = await api.get("/api/rooms");
    roomId.value = rooms.value[0]?.id;
    await load();
    timer = setInterval(() => void perform(load), 60000);
  }),
);
onUnmounted(() => clearInterval(timer));
</script>
<template>
  <div class="page-heading">
    <div>
      <span class="eyebrow">ROOM DISPLAY</span>
      <h1>教室签到屏</h1>
      <p>模拟教室现场屏幕，仅向有展示权限的管理员开放。</p>
    </div>
    <el-select v-model="roomId" @change="perform(load)" style="width: 240px"
      ><el-option v-for="r in rooms" :key="r.id" :label="r.name" :value="r.id"
    /></el-select>
  </div>
  <section class="checkin-display">
    <span class="eyebrow">欢迎来到</span>
    <h2>{{ rooms.find((r) => r.id === roomId)?.name }}</h2>
    <p>请在「我的预约」中输入当日编码，完成到场签到。</p>
    <div class="daily-code">{{ code }}</div>
    <span>{{ date }} · 北京时间 · 每日更新</span
    ><small>开始后 15 分钟仍未签到将自动取消预约。请共同维护空间秩序。</small>
  </section>
</template>
