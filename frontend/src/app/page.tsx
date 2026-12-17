import { redirect } from "next/navigation";

export default function Home() {
  redirect("/profile"); // proxy already sent anonymous users to /login
}