export interface Identity {
  id: number;
  username: string;
  name: string;
  department: string;
  roles: string[];
  permissions: string[];
  version: number;
}
export interface Room {
  id: number;
  name: string;
  building: string;
  department: string;
  opensAt: string;
  closesAt: string;
  active: boolean;
}
export interface Seat {
  id: number;
  roomId: number;
  code: string;
  socket: string;
  active: boolean;
}
export interface AvailableSeat extends Seat {
  roomName: string;
  building: string;
}
export interface Reservation {
  id: string;
  userId: number;
  userName: string;
  roomId: number;
  roomName: string;
  seatId: number;
  seatCode: string;
  startsAt: string;
  endsAt: string;
  status: string;
  createdAt: string;
  cancelReason?: string;
}
export interface RoomApplication {
  id: string;
  applicantId: number;
  applicantName: string;
  department: string;
  roomId: number;
  roomName: string;
  startsAt: string;
  endsAt: string;
  reason: string;
  participants: number;
  status: string;
  expiresAt: string;
  createdAt: string;
  lastError?: string;
  syncPending: boolean;
}
export interface RepairTicket {
  id: string;
  reporterId: number;
  reporterName: string;
  roomId: number;
  roomName: string;
  category: string;
  description: string;
  status: string;
  assignedTo?: number;
  assignedName?: string;
  dueAt?: string;
  createdAt: string;
  workNote?: string;
  acceptanceNote?: string;
  rating?: number;
  escalated: boolean;
  lastError?: string;
  syncPending: boolean;
}
export interface Notice {
  id: string;
  title: string;
  message: string;
  createdAt: string;
  readAt?: string;
  mailStatus: string;
}
export interface User {
  id: number;
  username: string;
  name: string;
  department: string;
  email: string;
  roles: string[];
  active: boolean;
  readonly canRepair: boolean;
  password?: string;
}
export interface Role {
  id: string;
  label: string;
  permissions: string;
}
export interface Policy {
  maxHours: number;
  approvalHours: number;
  repairHours: number;
}
