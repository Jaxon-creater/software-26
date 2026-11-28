<script setup lang="ts">
import { reactive, onMounted } from "vue";
import { ElMessage } from "element-plus";
import { api, perform } from "../api";
import type { Policy } from "../types";
const form = reactive<Policy>({
  maxHours: 4,
  approvalHours: 24,
  repairHours: 24,
});
onMounted(() =>
  perform(async () => Object.assign(form, await api.get("/api/policy"))),
);
async function save() {
  await perform(async () => {
    await api.put("/api/policy", form);
    ElMessage.success("策略已保存，将应用于后续创建的业务记录");
  });
}
</script>
<template>
  <div class="page-heading">
    <div>
      <span class="eyebrow">OPERATING POLICY</span>
      <h1>管理策略</h1>
      <p>明确规则，让资源公平、有序地使用。</p>
    </div>
  </div>
  <section class="panel narrow-panel">
    <el-form label-position="top"
      ><el-form-item label="单次个人预约最长时数"
        ><el-input-number v-model="form.maxHours" :min="1" :max="12" /><small
          class="field-help"
          >默认 4 小时，预约仍须满足整点和开放时间限制。</small
        ></el-form-item
      ><el-form-item label="每级审批时限（小时）"
        ><el-input-number
          v-model="form.approvalHours"
          :min="1"
          :max="168"
        /><small class="field-help"
          >不晚于申请的活动开始时间。已生成的截止时间保留。</small
        ></el-form-item
      ><el-form-item label="维修处理时限（小时）"
        ><el-input-number
          v-model="form.repairHours"
          :min="1"
          :max="720"
        /><small class="field-help"
          >派单时计算期限；超时未处理将通知调度与管理员。</small
        ></el-form-item
      ><el-button type="primary" @click="save">保存策略</el-button></el-form
    >
  </section>
</template>
