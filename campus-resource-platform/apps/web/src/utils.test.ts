import { describe, it, expect } from "vitest";
import { slot, label, formatTime } from "./utils";
describe("预约时间转换", () => {
  it("显式使用北京时间并转换 UTC", () => {
    expect(slot("2030-05-01", 9, 11)).toEqual({
      startsAt: "2030-05-01T01:00:00.000Z",
      endsAt: "2030-05-01T03:00:00.000Z",
    });
  });
  it("拒绝倒置时段", () => {
    expect(() => slot("2030-05-01", 11, 9)).toThrow();
  });
  it("业务状态有中文名称", () => {
    expect(label("NO_SHOW")).toBe("未签到违约");
    expect(label("IN_PROGRESS")).toBe("维修中");
  });
  it("空时间有稳定占位", () => {
    expect(formatTime()).toBe("—");
  });
});
