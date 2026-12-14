import { axiosClient } from "@/api/axiosClient";

/** Sends a message to the developer. The server keeps it and returns nothing. */
export async function sendFeedback(message: string): Promise<void> {
  await axiosClient.post("/feedback", { message });
}
