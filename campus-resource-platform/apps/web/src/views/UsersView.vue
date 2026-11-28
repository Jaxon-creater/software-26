<script setup lang="ts">
import { ref, reactive, onMounted } from "vue";
import { ElMessage } from "element-plus";
import { api, perform } from "../api";
import type { User, Role } from "../types";
import { useAuth } from "../stores/auth";
const auth = useAuth(),
  rows = ref<User[]>([]),
  roles = ref<Role[]>([]),
  dialog = ref(false),
  editing = ref<number>();
const form = reactive({
  username: "",
  name: "",
  department: "计算机学院",
  email: "",
  roles: ["STUDENT"],
  password: "",
  active: true,
});
async function load() {
  [rows.value, roles.value] = await Promise.all([
    api.get<User[]>("/api/users"),
    api.get<Role[]>("/api/roles"),
  ]);
}
function edit(u?: User) {
  editing.value = u?.id;
  Object.assign(
    form,
    {
      username: "",
      name: "",
      department: "计算机学院",
      email: "",
      roles: ["STUDENT"],
      password: "",
      active: true,
    },
    u ? { ...u, roles: [...u.roles] } : {},
  );
  dialog.value = true;
}
async function save() {
  await perform(async () => {
    const body = { ...form, password: form.password || undefined };
    if (editing.value) await api.put(`/api/users/${editing.value}`, body);
    else await api.post("/api/users", body);
    ElMessage.success("用户已保存；修改后的用户需重新登录");
    dialog.value = false;
    await load();
  });
}
onMounted(() => perform(load));
</script>
<template>
  <div class="page-heading">
    <div>
      <span class="eyebrow">IDENTITY & ACCESS</span>
      <h1>用户管理</h1>
      <p>账户与角色变更后，旧登录令牌失效。</p>
    </div>
    <el-button type="primary" @click="edit()">+ 创建用户</el-button>
  </div>
  <section class="panel">
    <el-table :data="rows"
      ><el-table-column prop="username" label="账号" /><el-table-column
        prop="name"
        label="姓名"
      /><el-table-column prop="department" label="院系" /><el-table-column
        prop="email"
        label="邮箱"
        min-width="180"
      /><el-table-column label="角色" min-width="180"
        ><template #default="{ row }"
          ><el-tag v-for="r in row.roles" :key="r" class="tag-gap">{{
            roles.find((x) => x.id === r)?.label || r
          }}</el-tag></template
        ></el-table-column
      ><el-table-column label="状态"
        ><template #default="{ row }">{{
          row.active ? "启用" : "停用"
        }}</template></el-table-column
      ><el-table-column label="操作"
        ><template #default="{ row }"
          ><el-button
            :disabled="row.id === auth.user?.id"
            type="primary"
            link
            @click="edit(row)"
            >编辑</el-button
          ></template
        ></el-table-column
      ></el-table
    >
  </section>
  <el-dialog
    v-model="dialog"
    :title="editing ? '编辑用户' : '创建用户'"
    width="500px"
    ><el-form label-position="top"
      ><div class="filter-row">
        <el-form-item label="账号"
          ><el-input v-model="form.username" maxlength="40" /></el-form-item
        ><el-form-item label="姓名"
          ><el-input v-model="form.name" maxlength="80"
        /></el-form-item>
      </div>
      <el-form-item label="院系"
        ><el-input v-model="form.department" maxlength="80" /></el-form-item
      ><el-form-item label="通知邮箱"
        ><el-input v-model="form.email" /></el-form-item
      ><el-form-item label="角色"
        ><el-select v-model="form.roles" multiple style="width: 100%"
          ><el-option
            v-for="r in roles"
            :key="r.id"
            :label="r.label"
            :value="r.id" /></el-select></el-form-item
      ><el-form-item
        :label="editing ? '新密码（留空保留）' : '初始密码（至少 8 位）'"
        ><el-input
          v-model="form.password"
          type="password"
          show-password
          autocomplete="new-password" /></el-form-item
      ><el-switch v-model="form.active" active-text="账户启用" /></el-form
    ><template #footer
      ><el-button @click="dialog = false">取消</el-button
      ><el-button type="primary" @click="save">保存用户</el-button></template
    ></el-dialog
  >
</template>
