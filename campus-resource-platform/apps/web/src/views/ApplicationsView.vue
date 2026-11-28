<script setup lang="ts">
import { ref, onMounted, onUnmounted } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import { api, perform } from "../api";
import { useAuth } from "../stores/auth";
import type { Room, RoomApplication } from "../types";
import TimeFields from "../components/TimeFields.vue";
import StatusTag from "../components/StatusTag.vue";
import { formatTime, slot, tomorrow } from "../utils";
const auth = useAuth(),
  rooms = ref<Room[]>([]),
  rows = ref<RoomApplication[]>([]),
  day = ref(tomorrow()),
  start = ref(14),
  end = ref(16),
  roomId = ref<number>(),
  reason = ref(""),
  participants = ref(10),
  creating = ref(false),
  detail = ref(false),
  actions = ref<
    {
      id: string;
      actorName: string;
      action: string;
      comment: string;
      createdAt: string;
    }[]
  >([]);
let timer: ReturnType<typeof setInterval>;
async function load() {
  rows.value = await api.get("/api/m2/applications");
}
async function submit() {
  if (!roomId.value || !reason.value.trim()) {
    ElMessage.warning("请选择教室并填写活动事由");
    return;
  }
  await perform(async () => {
    await api.post("/api/m2/applications", {
      roomId: roomId.value,
      reason: reason.value,
      participants: participants.value,
      ...slot(day.value, start.value, end.value),
    });
    ElMessage.success("申请已提交");
    creating.value = false;
    reason.value = "";
    await load();
  });
}
function canApprove(a: RoomApplication) {
  return (
    a.applicantId !== auth.user?.id &&
    ((a.status === "PENDING1" && auth.can("approval:level1")) ||
      (a.status === "PENDING2" && auth.can("approval:level2")))
  );
}
async function decide(a: RoomApplication, approve: boolean) {
  let comment;
  try {
    comment = (
      await ElMessageBox.prompt(
        "请填写审批意见",
        approve ? "通过申请" : "驳回申请",
        { inputValidator: (v: string) => !!v?.trim() || "请填写意见" },
      )
    ).value;
  } catch {
    return;
  }
  await perform(async () => {
    await api.post(`/api/m2/applications/${a.id}/decisions`, {
      approve,
      comment,
    });
    ElMessage.success("审批已提交，最终占用将由系统确认");
    await load();
  });
}
async function cancel(a: RoomApplication) {
  try {
    await ElMessageBox.confirm(
      "确定撤销申请？仅解除本申请造成的占用。",
      "撤销申请",
    );
  } catch {
    return;
  }
  await perform(async () => {
    await api.post(`/api/m2/applications/${a.id}/cancel`);
    await load();
  });
}
async function show(a: RoomApplication) {
  await perform(async () => {
    actions.value = await api.get(`/api/m2/applications/${a.id}/actions`);
    detail.value = true;
  });
}
onMounted(() =>
  perform(async () => {
    rooms.value = await api.get("/api/rooms");
    await load();
    timer = setInterval(() => {
      if (rows.value.some((r) => r.syncPending)) void perform(load);
    }, 4000);
  }),
);
onUnmounted(() => clearInterval(timer));
</script>
<template>
  <div class="page-heading">
    <div>
      <span class="eyebrow">SPACE FOR IDEAS</span>
      <h1>整教室申请</h1>
      <p>为活动预留空间。经两级审批后，系统再次检查并确认资源占用。</p>
    </div>
    <div>
      <el-button @click="perform(load)">刷新</el-button
      ><el-button
        v-if="auth.can('room:apply')"
        type="primary"
        @click="creating = !creating"
        >{{ creating ? "收起表单" : "+ 新建申请" }}</el-button
      >
    </div>
  </div>
  <section v-if="creating" class="panel">
    <h3>申请整间教室</h3>
    <el-form label-position="top"
      ><TimeFields v-model:day="day" v-model:start="start" v-model:end="end" />
      <div class="filter-row">
        <el-form-item label="教室"
          ><el-select v-model="roomId" placeholder="请选择" style="width: 240px"
            ><el-option
              v-for="r in rooms.filter((r) => r.active)"
              :key="r.id"
              :value="r.id"
              :label="r.name" /></el-select></el-form-item
        ><el-form-item label="预计人数"
          ><el-input-number v-model="participants" :min="1" :max="500"
        /></el-form-item>
      </div>
      <el-form-item label="活动事由"
        ><el-input
          v-model="reason"
          maxlength="240"
          show-word-limit
          placeholder="说明活动内容与空间用途" /></el-form-item
      ><el-button type="primary" @click="submit">提交申请</el-button></el-form
    >
  </section>
  <section class="panel">
    <el-table :data="rows" empty-text="暂无申请"
      ><el-table-column label="教室 / 申请人" min-width="180"
        ><template #default="{ row }"
          ><strong>{{ row.roomName }}</strong>
          <div class="muted">
            {{ row.applicantName }} · {{ row.participants }} 人
          </div></template
        ></el-table-column
      ><el-table-column label="时段 / 用途" min-width="250"
        ><template #default="{ row }"
          >{{ formatTime(row.startsAt) }} — {{ formatTime(row.endsAt) }}
          <p class="muted">{{ row.reason }}</p></template
        ></el-table-column
      ><el-table-column label="审批进度" min-width="210"
        ><template #default="{ row }"
          ><StatusTag :status="row.status" /><small
            v-if="row.status.startsWith('PENDING')"
            class="block muted"
            >截止 {{ formatTime(row.expiresAt) }}</small
          ><small v-if="row.lastError" class="block error-text">{{
            row.lastError
          }}</small></template
        ></el-table-column
      ><el-table-column label="操作" min-width="230"
        ><template #default="{ row }"
          ><template v-if="canApprove(row)"
            ><el-button type="primary" link @click="decide(row, true)"
              >通过</el-button
            ><el-button type="danger" link @click="decide(row, false)"
              >驳回</el-button
            ></template
          ><el-button
            v-if="
              (row.applicantId === auth.user?.id || auth.can('room:manage')) &&
              [
                'PENDING1',
                'PENDING2',
                'SYNC_PENDING',
                'APPROVED',
                'IMPACTED',
              ].includes(row.status)
            "
            link
            @click="cancel(row)"
            >撤销</el-button
          ><el-button link @click="show(row)">记录</el-button></template
        ></el-table-column
      ></el-table
    >
  </section>
  <el-drawer v-model="detail" title="审批过程" size="450px"
    ><el-timeline
      ><el-timeline-item
        v-for="a in actions"
        :key="a.id"
        :timestamp="formatTime(a.createdAt)"
        ><strong>{{ a.actorName }} · {{ a.action }}</strong>
        <p>{{ a.comment }}</p></el-timeline-item
      ></el-timeline
    ></el-drawer
  >
</template>
