import axios from "axios";
import { ElMessage } from "element-plus";
export const client = axios.create({ timeout: 15000 });
client.interceptors.request.use((config) => {
  const token = sessionStorage.getItem("campus-token");
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});
client.interceptors.response.use(
  (r) => r,
  (error) => {
    ElMessage.error(
      error.response?.data?.message || "请求失败，请检查后端连接",
    );
    if (
      error.response?.status === 401 &&
      !String(error.config?.url).includes("/login")
    ) {
      sessionStorage.removeItem("campus-token");
      if (location.pathname !== "/login") location.assign("/login");
    }
    return Promise.reject(error);
  },
);
export const api = {
  get: async <T>(url: string) => (await client.get<T>(url)).data,
  post: async <T>(url: string, data?: unknown) =>
    (await client.post<T>(url, data)).data,
  put: async <T>(url: string, data?: unknown) =>
    (await client.put<T>(url, data)).data,
};
export async function perform(action: () => Promise<unknown>) {
  try {
    await action();
  } catch {
    /* 错误已由统一请求层提示，保留页面和表单供重试。 */
  }
}
