export const labels: Record<string, string> = {
  BOOKED: "待签到",
  CHECKED_IN: "使用中",
  COMPLETED: "已完成",
  CANCELLED: "已取消",
  NO_SHOW: "未签到违约",
  PENDING1: "待院系审批",
  PENDING2: "待空间审批",
  SYNC_PENDING: "占用同步中",
  APPROVED: "已批准",
  REJECTED: "已驳回",
  EXPIRED: "已超时撤销",
  CONFLICT: "占用冲突",
  IMPACTED: "受维修影响",
  CANCEL_PENDING: "取消同步中",
  REPORTED: "已上报",
  ASSIGNED: "已派单",
  START_PENDING: "下架同步中",
  IN_PROGRESS: "维修中",
  AWAITING_ACCEPTANCE: "待验收",
  FINISH_PENDING: "恢复同步中",
  NONE: "无插座",
  FIXED: "固定插座",
  RAIL: "移动导轨插座",
  USER_CANCEL: "用户取消",
  MAINTENANCE: "教室维修",
  NO_CHECK_IN: "超时未签到",
};
export const label = (key: string) => labels[key] || key;
export const formatTime = (s?: string) =>
  s
    ? new Date(s).toLocaleString("zh-CN", {
        timeZone: "Asia/Shanghai",
        hour12: false,
        month: "2-digit",
        day: "2-digit",
        hour: "2-digit",
        minute: "2-digit",
      })
    : "—";
export function tomorrow() {
  const d = new Date();
  d.setDate(d.getDate() + 1);
  return new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Shanghai" }).format(
    d,
  );
}
export function slot(day: string, start: number, end: number) {
  if (!day || end <= start) throw Error("请选择有效时间段");
  return {
    startsAt: new Date(
      `${day}T${String(start).padStart(2, "0")}:00:00+08:00`,
    ).toISOString(),
    endsAt: new Date(
      `${day}T${String(end).padStart(2, "0")}:00:00+08:00`,
    ).toISOString(),
  };
}
