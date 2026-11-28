<script setup lang="ts">
import { ref, onMounted } from "vue";
import { api, perform } from "../api";
import { formatTime, label } from "../utils";
interface Audit {
  id: string;
  actorId: number;
  source: string;
  action: string;
  objectId: string;
  detail: string;
  createdAt: string;
}
interface Event {
  id: string;
  roomId: number;
  seatId?: number;
  sourceType: string;
  sourceId: string;
  action: string;
  detail: string;
  createdAt: string;
}
interface Block {
  id: string;
  roomId: number;
  sourceType: string;
  sourceId: string;
  sourceVersion: number;
  startsAt: string;
  endsAt?: string;
  active: boolean;
}
const rows = ref<Audit[]>([]),
  events = ref<Event[]>([]),
  blocks = ref<Block[]>([]),
  tab = ref("audits");
async function load() {
  [rows.value, events.value, blocks.value] = await Promise.all([
    api.get<Audit[]>("/api/audits"),
    api.get<Event[]>("/api/m1/events"),
    api.get<Block[]>("/api/m1/blocks"),
  ]);
}
onMounted(() => perform(load));
</script>
<template>
  <div class="page-heading">
    <div>
      <span class="eyebrow">TRACE EVERY CHANGE</span>
      <h1>审计与状态追溯</h1>
      <p>从每条状态记录，追溯到预约、整室申请或报修工单。</p>
    </div>
    <el-button @click="perform(load)">刷新记录</el-button>
  </div>
  <section class="panel">
    <el-tabs v-model="tab"
      ><el-tab-pane label="操作审计" name="audits"
        ><el-table :data="rows"
          ><el-table-column label="时间" width="155"
            ><template #default="{ row }">{{
              formatTime(row.createdAt)
            }}</template></el-table-column
          ><el-table-column
            prop="source"
            label="服务"
            width="80" /><el-table-column
            prop="actorId"
            label="操作者 ID"
            width="100" /><el-table-column
            prop="action"
            label="动作"
            min-width="130" /><el-table-column
            prop="objectId"
            label="对象 ID"
            min-width="260" /><el-table-column
            prop="detail"
            label="说明"
            min-width="180" /></el-table></el-tab-pane
      ><el-tab-pane label="资源状态事件" name="events"
        ><el-table :data="events"
          ><el-table-column label="时间" width="155"
            ><template #default="{ row }">{{
              formatTime(row.createdAt)
            }}</template></el-table-column
          ><el-table-column
            prop="roomId"
            label="教室 ID"
            width="90" /><el-table-column
            prop="sourceType"
            label="来源"
            width="80" /><el-table-column
            prop="sourceId"
            label="来源记录 ID"
            min-width="270" /><el-table-column
            prop="action"
            label="动作" /><el-table-column
            prop="detail"
            label="说明" /></el-table></el-tab-pane
      ><el-tab-pane label="整室与维修限制" name="blocks"
        ><el-table :data="blocks"
          ><el-table-column
            prop="roomId"
            label="教室 ID"
            width="90"
          /><el-table-column
            prop="sourceType"
            label="来源"
            width="80"
          /><el-table-column
            prop="sourceId"
            label="来源记录 ID"
            min-width="260"
          /><el-table-column
            prop="sourceVersion"
            label="版本"
            width="75"
          /><el-table-column label="时间范围" min-width="200"
            ><template #default="{ row }"
              >{{ formatTime(row.startsAt) }} →
              {{ row.endsAt ? formatTime(row.endsAt) : "验收后解除" }}</template
            ></el-table-column
          ><el-table-column label="状态"
            ><template #default="{ row }"
              ><el-tag :type="row.active ? 'warning' : 'info'">{{
                row.active ? "限制生效" : "本来源已解除"
              }}</el-tag></template
            ></el-table-column
          ></el-table
        ></el-tab-pane
      ></el-tabs
    >
  </section>
</template>
