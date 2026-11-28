<script setup lang="ts">
import { ref, onMounted, computed } from "vue";
import { useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import { api, perform } from "../api";
import type { Reservation } from "../types";
import { useAuth } from "../stores/auth";
import StatusTag from "../components/StatusTag.vue";
import { formatTime, label } from "../utils";
const auth = useAuth(),
  router = useRouter(),
  rows = ref<Reservation[]>([]),
  status = ref(""),
  all = ref(false),
  loading = ref(false);
const filtered = computed(() =>
  rows.value.filter((r) => !status.value || r.status === status.value),
);
async function load() {
  loading.value = true;
  await perform(
    async () =>
      (rows.value = await api.get(`/api/m1/reservations?all=${all.value}`)),
  );
  loading.value = false;
}
async function checkin(r: Reservation) {
  let code;
  try {
    code = (
      await ElMessageBox.prompt("输入教室屏幕显示的当日编码", "到场签到", {
        inputPattern: /^\d{6}$/,
        inputErrorMessage: "请输入 6 位数字",
        confirmButtonText: "签到",
        cancelButtonText: "取消",
      })
    ).value;
  } catch {
    return;
  }
  await perform(async () => {
    await api.post(`/api/m1/reservations/${r.id}/check-in`, { code });
    ElMessage.success("签到成功");
    await load();
  });
}
async function cancel(r: Reservation) {
  try {
    await ElMessageBox.confirm("取消后座位将立即释放，确认取消？", "取消预约");
  } catch {
    return;
  }
  await perform(async () => {
    await api.post(`/api/m1/reservations/${r.id}/cancel`);
    ElMessage.success("预约已取消");
    await load();
  });
}
onMounted(load);
</script>
<template>
  <div class="page-heading">
    <div>
      <span class="eyebrow">MY RESERVATIONS</span>
      <h1>{{ all ? "预约管理" : "我的预约" }}</h1>
      <p>开始前 15 分钟至开始后 15 分钟可签到，超时未签到会记录违约。</p>
    </div>
    <el-button @click="load">刷新记录</el-button>
  </div>
  <section class="panel">
    <div class="toolbar">
      <el-select
        v-model="status"
        style="width: 180px"
        placeholder="全部状态"
        clearable
        ><el-option
          v-for="s in [
            'BOOKED',
            'CHECKED_IN',
            'COMPLETED',
            'CANCELLED',
            'NO_SHOW',
          ]"
          :key="s"
          :value="s"
          :label="label(s)" /></el-select
      ><el-switch
        v-if="auth.can('reservation:manage')"
        v-model="all"
        active-text="管理全部预约"
        @change="load"
      />
    </div>
    <el-table
      :data="filtered"
      v-loading="loading"
      empty-text="暂无预约，先去找个好座位吧"
      ><el-table-column label="空间 / 座位" min-width="180"
        ><template #default="{ row }"
          ><strong>{{ row.roomName }}</strong>
          <div class="muted">
            {{ row.seatCode }} <span v-if="all">· {{ row.userName }}</span>
          </div></template
        ></el-table-column
      ><el-table-column label="预约时间" min-width="220"
        ><template #default="{ row }"
          >{{ formatTime(row.startsAt) }} —
          {{ formatTime(row.endsAt) }}</template
        ></el-table-column
      ><el-table-column label="状态" min-width="130"
        ><template #default="{ row }"
          ><StatusTag :status="row.status" /><small
            v-if="row.cancelReason"
            class="block muted"
            >{{ label(row.cancelReason) }}</small
          ></template
        ></el-table-column
      ><el-table-column label="操作" min-width="240"
        ><template #default="{ row }"
          ><el-button
            v-if="row.status === 'BOOKED' && row.userId === auth.user?.id"
            type="primary"
            link
            @click="checkin(row)"
            >签到</el-button
          ><el-button
            v-if="['BOOKED', 'CHECKED_IN'].includes(row.status)"
            type="danger"
            link
            @click="cancel(row)"
            >取消</el-button
          ><el-button
            v-if="auth.can('reservation:create')"
            link
            @click="
              router.push({
                path: '/seats',
                query: { seatId: row.seatId, roomId: row.roomId },
              })
            "
            >再次预约</el-button
          ></template
        ></el-table-column
      ></el-table
    >
  </section>
</template>
