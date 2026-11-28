<script setup lang="ts">
import { ref, onMounted } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import { useRoute } from "vue-router";
import { api, perform } from "../api";
import { useAuth } from "../stores/auth";
import type { Room, AvailableSeat, Policy } from "../types";
import TimeFields from "../components/TimeFields.vue";
import { tomorrow, slot, label } from "../utils";
const auth = useAuth(),
  route = useRoute(),
  rooms = ref<Room[]>([]),
  seats = ref<AvailableSeat[]>([]),
  day = ref(tomorrow()),
  start = ref(9),
  end = ref(11),
  roomId = ref<number>(),
  socket = ref(""),
  loading = ref(false),
  searched = ref(false),
  maxHours = ref(4);
async function search() {
  loading.value = true;
  await perform(async () => {
    const range = slot(day.value, start.value, end.value);
    const qs = new URLSearchParams({
      start: range.startsAt,
      end: range.endsAt,
      socket: socket.value,
    });
    if (roomId.value) qs.set("roomId", String(roomId.value));
    seats.value = await api.get(`/api/m1/seats/available?${qs}`);
    searched.value = true;
  });
  loading.value = false;
}
async function book(seat: AvailableSeat) {
  try {
    await ElMessageBox.confirm(
      `预约 ${seat.roomName} ${seat.code}，${day.value} ${start.value}:00–${end.value}:00？`,
      "确认预约",
      { confirmButtonText: "确认预约", cancelButtonText: "再看看" },
    );
  } catch {
    return;
  }
  await perform(async () => {
    await api.post("/api/m1/reservations", {
      seatId: seat.id,
      ...slot(day.value, start.value, end.value),
    });
    ElMessage.success("预约成功，请在我的预约中查看并按时签到");
    await search();
  });
}
onMounted(() =>
  perform(async () => {
    rooms.value = await api.get("/api/rooms");
    maxHours.value = (await api.get<Policy>("/api/policy")).maxHours;
    if (route.query.roomId) roomId.value = Number(route.query.roomId);
    await search();
  }),
);
</script>
<template>
  <div class="page-heading">
    <div>
      <span class="eyebrow">FIND YOUR FOCUS</span>
      <h1>找个好座位</h1>
      <p>挑一个时段，找一处适合专注的空间。</p>
    </div>
    <span class="date-pill">单次最多 {{ maxHours }} 小时</span>
  </div>
  <section class="panel filter-panel">
    <el-form label-position="top"
      ><TimeFields v-model:day="day" v-model:start="start" v-model:end="end" />
      <div class="filter-row">
        <el-form-item label="教室"
          ><el-select
            v-model="roomId"
            clearable
            placeholder="全部教室"
            style="width: 240px"
            ><el-option
              v-for="r in rooms.filter((r) => r.active)"
              :key="r.id"
              :value="r.id"
              :label="r.name" /></el-select></el-form-item
        ><el-form-item label="插座偏好"
          ><el-select v-model="socket" style="width: 180px"
            ><el-option label="不限" value="" /><el-option
              label="固定插座"
              value="FIXED" /><el-option
              label="移动导轨插座"
              value="RAIL" /></el-select></el-form-item
        ><el-button
          type="primary"
          size="large"
          :loading="loading"
          @click="search"
          >查询可用座位</el-button
        >
      </div></el-form
    >
  </section>
  <div class="section-title">
    <h3>{{ searched ? `找到 ${seats.length} 个可用座位` : "查询可用座位" }}</h3>
    <span class="muted">已排除预约、整室占用及维修限制</span>
  </div>
  <el-empty
    v-if="searched && !seats.length"
    description="这个时间暂时没有合适座位，换个时段试试"
  />
  <div v-loading="loading" class="seat-grid">
    <article
      v-for="s in seats"
      :key="s.id"
      class="seat-card"
      :class="{ highlight: Number(route.query.seatId) === s.id }"
    >
      <div class="seat-card-top">
        <span class="seat-symbol">▦</span
        ><el-tag type="success" round>可预约</el-tag>
      </div>
      <span class="muted">{{ s.building }}</span>
      <h3>{{ s.roomName }}</h3>
      <div class="seat-number">{{ s.code }}</div>
      <div class="seat-card-bottom">
        <span>{{ label(s.socket) }}</span
        ><el-button
          v-if="auth.can('reservation:create')"
          type="primary"
          plain
          @click="book(s)"
          >预约此座位</el-button
        >
      </div>
    </article>
  </div>
</template>
