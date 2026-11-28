<script setup lang="ts">
import { ref, onMounted } from "vue";
import { api, perform } from "../api";
import { label } from "../utils";
const data = ref<{
  total: number;
  states: Record<string, number>;
  activeBlocks: number;
  byRoom: { room: string; reservations: number }[];
}>({ total: 0, states: {}, activeBlocks: 0, byRoom: [] });
async function load() {
  data.value = await api.get("/api/m1/stats");
}
onMounted(() => perform(load));
</script>
<template>
  <div class="page-heading">
    <div>
      <span class="eyebrow">SPACE IN NUMBERS</span>
      <h1>运营统计</h1>
      <p>以汇总数据理解预约情况，不向运营角色开放学生详细行踪。</p>
    </div>
    <el-button @click="perform(load)">刷新数据</el-button>
  </div>
  <div class="metric-grid">
    <div class="metric">
      <span>全部预约</span><strong>{{ data.total }}</strong>
    </div>
    <div class="metric">
      <span>正常完成</span><strong>{{ data.states.COMPLETED || 0 }}</strong>
    </div>
    <div class="metric">
      <span>未签到违约</span><strong>{{ data.states.NO_SHOW || 0 }}</strong>
    </div>
    <div class="metric">
      <span>生效资源限制</span><strong>{{ data.activeBlocks }}</strong>
    </div>
  </div>
  <div class="two-columns">
    <section class="panel">
      <h3>预约状态分布</h3>
      <div v-for="(count, status) in data.states" :key="status" class="bar-row">
        <span>{{ label(String(status)) }}</span
        ><el-progress
          :percentage="data.total ? Math.round((count / data.total) * 100) : 0"
          :show-text="false"
        /><strong>{{ count }}</strong>
      </div>
    </section>
    <section class="panel">
      <h3>教室预约量</h3>
      <el-table :data="data.byRoom"
        ><el-table-column prop="room" label="教室" /><el-table-column
          prop="reservations"
          label="累计预约次数"
      /></el-table>
    </section>
  </div>
</template>
