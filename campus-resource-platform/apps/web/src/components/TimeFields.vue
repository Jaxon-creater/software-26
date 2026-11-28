<script setup lang="ts">
const day = defineModel<string>("day", { required: true });
const start = defineModel<number>("start", { required: true });
const end = defineModel<number>("end", { required: true });
</script>
<template>
  <div class="time-fields">
    <el-form-item label="日期（北京时间）"
      ><el-date-picker
        v-model="day"
        type="date"
        value-format="YYYY-MM-DD"
        placeholder="选择日期"
        style="width: 180px" /></el-form-item
    ><el-form-item label="开始"
      ><el-select v-model="start" style="width: 105px"
        ><el-option
          v-for="h in 24"
          :key="h"
          :value="h - 1"
          :label="`${String(h - 1).padStart(2, '0')}:00`" /></el-select></el-form-item
    ><el-form-item label="结束"
      ><el-select v-model="end" style="width: 105px"
        ><el-option
          v-for="h in 24"
          :key="h"
          :value="h - 1"
          :label="`${String(h - 1).padStart(2, '0')}:00`" /></el-select
    ></el-form-item>
  </div>
</template>
