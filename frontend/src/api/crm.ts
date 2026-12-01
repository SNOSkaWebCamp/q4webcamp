import { getAccessToken } from "./session";

export type BookingStatus = "PENDING" | "CONFIRMED" | "CHECKED_IN" | "CHECKED_OUT" | "CANCELLED";
export interface TimelineBooking {
  id: number;
  petName: string;
  checkInDate: string;
  checkOutDate: string;
  status: BookingStatus;
}

export interface TimelineBox {
  id: number;
  name: string;
  size: "S" | "M" | "L";
  isActive: boolean;
  bookings: TimelineBooking[];
}

export interface TimelineResponse {
  boxes: TimelineBox[];
}

interface ApiError {
  message?: string;
}

export async function getTimeline(from: string, to: string): Promise<TimelineResponse> {
  const token = getAccessToken();
  const response = await fetch(`/api/v1/timeline?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`, {
    headers: {
      Accept: "application/json",
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
  });

  const data = await response.json().catch(() => ({})) as TimelineResponse & ApiError;
  if (!response.ok) {
    throw new Error(data.message || "Не удалось загрузить таймлайн.");
  }
  return data;
}
