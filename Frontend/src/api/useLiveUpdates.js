import { useEffect, useState } from "react";

export function useLiveUpdates(token, onChange) {
  const [live, setLive] = useState(false);
  useEffect(() => {
    if (!token) return;
    let socket;
    let timer;
    let stopped = false;

    function connect() {
      const url = new URL("/ws", location.origin);
      url.protocol = location.protocol === "https:" ? "wss:" : "ws:";
      socket = new WebSocket(url);
      socket.onopen = () =>
        socket.send(JSON.stringify({ type: "authenticate", token }));
      socket.onmessage = (event) => {
        if (stopped) return;
        const { type } = JSON.parse(event.data);
        if (type === "authenticated") setLive(true);
        if (type === "authenticated" || type?.endsWith(".changed")) onChange();
      };
      socket.onclose = () => {
        if (stopped) return;
        setLive(false);
        timer = setTimeout(connect, 3000);
      };
    }

    connect();
    return () => {
      stopped = true;
      clearTimeout(timer);
      socket.close();
    };
  }, [token, onChange]);
  return Boolean(token) && live;
}
