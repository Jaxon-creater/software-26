<script setup lang="ts">
import { label } from "../utils";
defineProps<{ status: string }>();
const type = (s: string) =>
  ["COMPLETED", "APPROVED", "CHECKED_IN"].includes(s)
    ? "success"
    : ["NO_SHOW", "CONFLICT", "IMPACTED", "REJECTED"].includes(s)
      ? "danger"
      : ["CANCELLED", "EXPIRED"].includes(s)
        ? "info"
        : "warning";
</script>
<template>
  <el-tag :type="type(status)" effect="light" round>{{ label(status) }}</el-tag>
</template>
