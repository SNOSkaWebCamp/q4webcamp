export function homeRouteForRole(role: string | undefined): string {
  return role === "ADMIN" ? "/admin/timeline" : "/owner/bookings";
}
