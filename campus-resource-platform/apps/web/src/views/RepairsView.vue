<script setup lang="ts">
import { ref, onMounted, onUnmounted } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import { api, perform } from "../api";
import { useAuth } from "../stores/auth";
import type { Room, RepairTicket, User } from "../types";
import StatusTag from "../components/StatusTag.vue";
import { formatTime } from "../utils";
const auth = useAuth(),
  rows = ref<RepairTicket[]>([]),
  rooms = ref<Room[]>([]),
  workers = ref<User[]>([]),
  creating = ref(false),
  roomId = ref<number>(),
  category = ref("设施故障"),
  description = ref(""),
  assigning = ref(false),
  current = ref<RepairTicket>(),
  workerId = ref<number>(),
  accepting = ref(false),
  pass = ref(true),
  rating = ref(5),
  note = ref(""),
  detail = ref(false),
  events = ref<
    { id: string; action: string; detail: string; createdAt: string }[]
  >([]);
let timer: ReturnType<typeof setInterval>;
async function load() {
  rows.value = await api.get("/api/m3/tickets");
}
async function report() {
  if (!roomId.value || !description.value.trim()) {
    ElMessage.warning("请选择教室并描述故障");
    return;
  }
  await perform(async () => {
    await api.post("/api/m3/tickets", {
      roomId: roomId.value,
      category: category.value,
      description: description.value,
    });
    creating.value = false;
    description.value = "";
    ElMessage.success("报修已提交");
    await load();
  });
}
async function assign(t: RepairTicket) {
  current.value = t;
  await perform(async () => {
    workers.value = (await api.get<User[]>("/api/users")).filter(
      (u) => u.active && u.canRepair,
    );
    workerId.value = workers.value.find((u) => u.id === t.assignedTo)?.id;
    assigning.value = true;
  });
}
async function saveAssign() {
  if (!current.value || !workerId.value) return;
  await perform(async () => {
    await api.post(`/api/m3/tickets/${current.value!.id}/assign`, {
      technicianId: workerId.value,
    });
    assigning.value = false;
    await load();
  });
}
async function start(t: RepairTicket) {
  try {
    await ElMessageBox.confirm(
      "开始维修将下架该室全部座位，并取消受影响个人预约（不记学生违约）。",
      "开始维修",
    );
  } catch {
    return;
  }
  await perform(async () => {
    await api.post(`/api/m3/tickets/${t.id}/start`);
    await load();
  });
}
async function complete(t: RepairTicket) {
  let note;
  try {
    note = (
      await ElMessageBox.prompt("请描述维修结果", "提交完工", {
        inputValidator: (v: string) => !!v?.trim() || "请填写结果",
      })
    ).value;
  } catch {
    return;
  }
  await perform(async () => {
    await api.post(`/api/m3/tickets/${t.id}/complete`, { note });
    await load();
  });
}
function acceptance(t: RepairTicket) {
  current.value = t;
  pass.value = true;
  rating.value = 5;
  note.value = "";
  accepting.value = true;
}
async function saveAcceptance() {
  if (!note.value.trim()) {
    ElMessage.warning("请填写验收意见");
    return;
  }
  await perform(async () => {
    await api.post(`/api/m3/tickets/${current.value!.id}/acceptance`, {
      pass: pass.value,
      rating: pass.value ? rating.value : 0,
      note: note.value,
    });
    accepting.value = false;
    await load();
  });
}
async function cancel(t: RepairTicket) {
  try {
    await ElMessageBox.confirm("确定取消此报修？", "取消工单");
  } catch {
    return;
  }
  await perform(async () => {
    await api.post(`/api/m3/tickets/${t.id}/cancel`);
    await load();
  });
}
async function show(t: RepairTicket) {
  await perform(async () => {
    events.value = await api.get(`/api/m3/tickets/${t.id}/events`);
    detail.value = true;
  });
}
const canWork = (t: RepairTicket) =>
  auth.can("repair:work") &&
  (t.assignedTo === auth.user?.id || auth.can("repair:assign"));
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
      <span class="eyebrow">CARE FOR OUR SPACES</span>
      <h1>报修与维修</h1>
      <p>及时发现，协同处理。维修中的空间会自动暂停预约。</p>
    </div>
    <div>
      <el-button @click="perform(load)">刷新</el-button
      ><el-button
        v-if="auth.can('repair:create')"
        type="primary"
        @click="creating = !creating"
        >{{ creating ? "收起表单" : "+ 上报故障" }}</el-button
      >
    </div>
  </div>
  <section v-if="creating" class="panel">
    <el-form label-position="top"
      ><div class="filter-row">
        <el-form-item label="教室"
          ><el-select
            v-model="roomId"
            placeholder="选择故障所在教室"
            style="width: 260px"
            ><el-option
              v-for="r in rooms"
              :key="r.id"
              :value="r.id"
              :label="r.name" /></el-select></el-form-item
        ><el-form-item label="故障类型"
          ><el-select v-model="category" style="width: 180px"
            ><el-option
              v-for="c in ['设施故障', '电力与插座', '空调照明', '其他']"
              :key="c"
              :value="c" /></el-select
        ></el-form-item>
      </div>
      <el-form-item label="问题描述"
        ><el-input
          v-model="description"
          type="textarea"
          :rows="3"
          maxlength="240"
          show-word-limit
          placeholder="描述故障位置及现象" /></el-form-item
      ><el-button type="primary" @click="report">提交报修</el-button></el-form
    >
  </section>
  <section class="panel">
    <el-table :data="rows" empty-text="暂无报修工单"
      ><el-table-column label="故障 / 空间" min-width="250"
        ><template #default="{ row }"
          ><strong>{{ row.roomName }} · {{ row.category }}</strong>
          <p>{{ row.description }}</p>
          <small class="muted"
            >{{ row.reporterName }} · {{ formatTime(row.createdAt) }}</small
          ></template
        ></el-table-column
      ><el-table-column label="处理进度" min-width="200"
        ><template #default="{ row }"
          ><StatusTag :status="row.status" /><el-tag
            v-if="row.escalated"
            type="danger"
            size="small"
            >已超时升级</el-tag
          ><small v-if="row.assignedName" class="block muted"
            >维修：{{ row.assignedName }}</small
          ><small v-if="row.dueAt" class="block muted"
            >期限：{{ formatTime(row.dueAt) }}</small
          ><small v-if="row.lastError" class="block error-text">{{
            row.lastError
          }}</small></template
        ></el-table-column
      ><el-table-column label="结果" min-width="180"
        ><template #default="{ row }"
          ><p>{{ row.workNote || "—" }}</p>
          <small v-if="row.rating" class="muted"
            >评价 {{ row.rating }} / 5 · {{ row.acceptanceNote }}</small
          ></template
        ></el-table-column
      ><el-table-column label="操作" min-width="240"
        ><template #default="{ row }"
          ><el-button
            v-if="
              auth.can('repair:assign') &&
              ['REPORTED', 'ASSIGNED'].includes(row.status)
            "
            type="primary"
            link
            @click="assign(row)"
            >派单</el-button
          ><el-button
            v-if="canWork(row) && row.status === 'ASSIGNED'"
            type="primary"
            link
            @click="start(row)"
            >开始维修</el-button
          ><el-button
            v-if="canWork(row) && row.status === 'IN_PROGRESS'"
            type="primary"
            link
            @click="complete(row)"
            >提交完工</el-button
          ><el-button
            v-if="
              row.status === 'AWAITING_ACCEPTANCE' &&
              auth.can('repair:accept') &&
              (row.reporterId === auth.user?.id || auth.can('repair:assign'))
            "
            type="primary"
            link
            @click="acceptance(row)"
            >验收评价</el-button
          ><el-button
            v-if="
              ['REPORTED', 'ASSIGNED', 'START_PENDING'].includes(row.status) &&
              (row.reporterId === auth.user?.id || auth.can('repair:assign'))
            "
            type="danger"
            link
            @click="cancel(row)"
            >取消</el-button
          ><el-button link @click="show(row)">记录</el-button></template
        ></el-table-column
      ></el-table
    >
  </section>
  <el-dialog v-model="assigning" title="安排维修人员" width="420px"
    ><el-select
      v-model="workerId"
      placeholder="请选择维修人员"
      style="width: 100%"
      ><el-option
        v-for="u in workers"
        :key="u.id"
        :value="u.id"
        :label="`${u.name} (${u.username})`" /></el-select
    ><template #footer
      ><el-button @click="assigning = false">取消</el-button
      ><el-button type="primary" :disabled="!workerId" @click="saveAssign"
        >确认派单</el-button
      ></template
    ></el-dialog
  ><el-dialog v-model="accepting" title="验收与评价" width="460px"
    ><el-form label-position="top"
      ><el-form-item label="验收结果"
        ><el-radio-group v-model="pass"
          ><el-radio :value="true">通过，恢复空间</el-radio
          ><el-radio :value="false">不通过，继续维修</el-radio></el-radio-group
        ></el-form-item
      ><el-form-item v-if="pass" label="服务评分"
        ><el-rate v-model="rating" /></el-form-item
      ><el-form-item label="验收意见"
        ><el-input
          v-model="note"
          type="textarea"
          maxlength="240" /></el-form-item></el-form
    ><template #footer
      ><el-button @click="accepting = false">取消</el-button
      ><el-button type="primary" @click="saveAcceptance"
        >提交验收</el-button
      ></template
    ></el-dialog
  ><el-drawer v-model="detail" title="工单处理记录" size="450px"
    ><el-timeline
      ><el-timeline-item
        v-for="e in events"
        :key="e.id"
        :timestamp="formatTime(e.createdAt)"
        ><strong>{{ e.action }}</strong>
        <p>{{ e.detail }}</p></el-timeline-item
      ></el-timeline
    ></el-drawer
  >
</template>
