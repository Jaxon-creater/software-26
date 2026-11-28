-- 历史查询从按全表筛选改为按用户查询，索引升级不删除历史记录，旧应用仍兼容。
CREATE INDEX idx_reservation_user_history ON reservations(user_id, created_at DESC);
CREATE INDEX idx_room_block_window ON room_blocks(room_id, active, starts_at, ends_at);
