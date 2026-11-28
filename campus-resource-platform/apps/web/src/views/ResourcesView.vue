<script setup lang="ts">
import { ref, reactive, onMounted } from "vue";
import { ElMessage } from "element-plus";
import { api, perform } from "../api";
import type { Room, Seat } from "../types";
import { label } from "../utils";
const rooms = ref<Room[]>([]),
  seats = ref<Seat[]>([]),
  tab = ref("rooms"),
  dialog = ref(false),
  kind = ref("room"),
  editing = ref<number>(),
  roomFilter = ref<number>();
const form = reactive({
  name: "",
  building: "",
  department: "",
  opensAt: "08:00",
  closesAt: "22:00",
  active: true,
  roomId: 1,
  code: "",
  socket: "NONE",
});
async function load() {
  [rooms.value, seats.value] = await Promise.all([
    api.get<Room[]>("/api/rooms"),
    api.get<Seat[]>("/api/seats"),
  ]);
}
function edit(type: string, row?: Room | Seat) {
  kind.value = type;
  editing.value = row?.id;
  Object.assign(
    form,
    {
      name: "",
      building: "",
      department: "",
      opensAt: "08:00",
      closesAt: "22:00",
      active: true,
      roomId: rooms.value[0]?.id || 1,
      code: "",
      socket: "NONE",
    },
    row || {},
  );
  dialog.value = true;
}
async function save() {
  await perform(async () => {
    const data =
      kind.value === "room"
        ? {
            name: form.name,
            building: form.building,
            department: form.department,
            opensAt: form.opensAt,
            closesAt: form.closesAt,
            active: form.active,
          }
        : {
            roomId: form.roomId,
            code: form.code,
            socket: form.socket,
            active: form.active,
          };
    const url = `/api/${kind.value === "room" ? "rooms" : "seats"}`;
    if (editing.value) await api.put(`${url}/${editing.value}`, data);
    else await api.post(url, data);
    dialog.value = false;
    ElMessage.success("资源配置已保存");
    await load();
  });
}
onMounted(() => perform(load));
</script>
<template>
  <div class="page-heading">
    <div>
      <span class="eyebrow">RESOURCE MANAGEMENT</span>
      <h1>空间与座位</h1>
      <p>统一维护主数据。资源有未结束的预约或限制时，系统会阻止修改。</p>
    </div>
    <el-button @click="perform(load)">刷新</el-button>
  </div>
  <section class="panel">
    <el-tabs v-model="tab"
      ><el-tab-pane label="教室与开放时间" name="rooms"
        ><div class="toolbar">
          <span class="muted">院系留空表示校级公共空间</span
          ><el-button type="primary" @click="edit('room')"
            >+ 新增教室</el-button
          >
        </div>
        <el-table :data="rooms"
          ><el-table-column prop="name" label="教室" /><el-table-column
            prop="building"
            label="楼宇"
          /><el-table-column label="开放范围"
            ><template #default="{ row }">{{
              row.department || "全校公共"
            }}</template></el-table-column
          ><el-table-column label="开放时间"
            ><template #default="{ row }"
              >{{ row.opensAt }}–{{ row.closesAt }}</template
            ></el-table-column
          ><el-table-column label="状态"
            ><template #default="{ row }"
              ><el-tag :type="row.active ? 'success' : 'info'">{{
                row.active ? "开放" : "已注销/停用"
              }}</el-tag></template
            ></el-table-column
          ><el-table-column label="操作"
            ><template #default="{ row }"
              ><el-button link type="primary" @click="edit('room', row)"
                >编辑 / 停用</el-button
              ></template
            ></el-table-column
          ></el-table
        ></el-tab-pane
      ><el-tab-pane label="座位与插座" name="seats"
        ><div class="toolbar">
          <el-select
            v-model="roomFilter"
            clearable
            placeholder="按教室筛选"
            style="width: 230px"
            ><el-option
              v-for="r in rooms"
              :key="r.id"
              :label="r.name"
              :value="r.id" /></el-select
          ><el-button type="primary" @click="edit('seat')"
            >+ 新增座位</el-button
          >
        </div>
        <el-table
          :data="seats.filter((s) => !roomFilter || s.roomId === roomFilter)"
          ><el-table-column prop="code" label="编号" /><el-table-column
            label="教室"
            ><template #default="{ row }">{{
              rooms.find((r) => r.id === row.roomId)?.name
            }}</template></el-table-column
          ><el-table-column label="插座"
            ><template #default="{ row }">{{
              label(row.socket)
            }}</template></el-table-column
          ><el-table-column label="状态"
            ><template #default="{ row }">{{
              row.active ? "可使用" : "已注销/停用"
            }}</template></el-table-column
          ><el-table-column label="操作"
            ><template #default="{ row }"
              ><el-button link type="primary" @click="edit('seat', row)"
                >编辑 / 停用</el-button
              ></template
            ></el-table-column
          ></el-table
        ></el-tab-pane
      ></el-tabs
    >
  </section>
  <el-dialog
    v-model="dialog"
    :title="`${editing ? '编辑' : '新增'}${kind === 'room' ? '教室' : '座位'}`"
    width="500px"
    ><el-form label-position="top"
      ><template v-if="kind === 'room'"
        ><el-form-item label="教室名称"
          ><el-input v-model="form.name" maxlength="100" /></el-form-item
        ><el-form-item label="楼宇"
          ><el-input v-model="form.building" maxlength="100" /></el-form-item
        ><el-form-item label="所属院系（公共空间留空）"
          ><el-input v-model="form.department" maxlength="100"
        /></el-form-item>
        <div class="filter-row">
          <el-form-item label="开放时间"
            ><el-time-select
              v-model="form.opensAt"
              start="00:00"
              step="01:00"
              end="23:00"
              style="width: 170px" /></el-form-item
          ><el-form-item label="关闭时间"
            ><el-time-select
              v-model="form.closesAt"
              start="01:00"
              step="01:00"
              end="23:00"
              style="width: 170px"
          /></el-form-item></div></template
      ><template v-else
        ><el-form-item label="所属教室"
          ><el-select v-model="form.roomId" style="width: 100%"
            ><el-option
              v-for="r in rooms"
              :key="r.id"
              :label="r.name"
              :value="r.id" /></el-select></el-form-item
        ><el-form-item label="座位编号"
          ><el-input v-model="form.code" maxlength="40" /></el-form-item
        ><el-form-item label="插座"
          ><el-select v-model="form.socket"
            ><el-option
              v-for="v in ['NONE', 'FIXED', 'RAIL']"
              :key="v"
              :label="label(v)"
              :value="v" /></el-select></el-form-item></template
      ><el-form-item label="启用状态"
        ><el-switch
          v-model="form.active"
          active-text="启用"
          inactive-text="停用，保留历史" /></el-form-item></el-form
    ><template #footer
      ><el-button @click="dialog = false">取消</el-button
      ><el-button type="primary" @click="save">保存配置</el-button></template
    ></el-dialog
  >
</template>
