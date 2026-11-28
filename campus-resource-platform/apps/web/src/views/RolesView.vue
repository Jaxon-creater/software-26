<script setup lang="ts">
import { ref, reactive, onMounted } from "vue";
import { ElMessage } from "element-plus";
import { api, perform } from "../api";
import type { Role } from "../types";
const rows = ref<Role[]>([]),
  permissions = ref<string[]>([]),
  dialog = ref(false),
  editing = ref(false);
const form = reactive({ id: "", label: "", permissions: [] as string[] });
async function load() {
  [rows.value, permissions.value] = await Promise.all([
    api.get<Role[]>("/api/roles"),
    api.get<string[]>("/api/permissions"),
  ]);
}
function edit(r?: Role) {
  editing.value = !!r;
  Object.assign(form, {
    id: r?.id || "",
    label: r?.label || "",
    permissions: r?.permissions.split(",") || [],
  });
  dialog.value = true;
}
async function save() {
  await perform(async () => {
    await api.post("/api/roles", form);
    dialog.value = false;
    ElMessage.success("角色已保存，受影响账户需重新登录");
    await load();
  });
}
onMounted(() => perform(load));
</script>
<template>
  <div class="page-heading">
    <div>
      <span class="eyebrow">ROLE GOVERNANCE</span>
      <h1>角色与权限</h1>
      <p>组合已有业务权限，创建教室管理员、运营管理员等角色。</p>
    </div>
    <el-button type="primary" @click="edit()">+ 新建角色</el-button>
  </div>
  <div class="role-grid">
    <section v-for="r in rows" :key="r.id" class="panel">
      <div class="section-title">
        <h3>{{ r.label }}</h3>
        <el-button v-if="r.id !== 'ADMIN'" link @click="edit(r)"
          >编辑</el-button
        >
      </div>
      <span class="eyebrow">{{ r.id }}</span>
      <div class="permission-tags">
        <el-tag v-for="p in r.permissions.split(',')" :key="p" type="info">{{
          p
        }}</el-tag>
      </div>
    </section>
  </div>
  <el-dialog v-model="dialog" title="配置角色" width="600px"
    ><el-form label-position="top"
      ><el-form-item label="角色编码（大写字母、数字和下划线）"
        ><el-input
          v-model="form.id"
          :disabled="editing"
          maxlength="40" /></el-form-item
      ><el-form-item label="角色名称"
        ><el-input v-model="form.label" maxlength="80" /></el-form-item
      ><el-form-item label="业务权限"
        ><el-checkbox-group v-model="form.permissions"
          ><el-checkbox v-for="p in permissions" :key="p" :value="p">{{
            p
          }}</el-checkbox></el-checkbox-group
        ></el-form-item
      ></el-form
    ><template #footer
      ><el-button @click="dialog = false">取消</el-button
      ><el-button type="primary" @click="save">保存角色</el-button></template
    ></el-dialog
  >
</template>
