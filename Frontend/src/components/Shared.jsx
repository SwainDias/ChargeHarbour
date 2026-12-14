export function Title({ title }) {
  return <h1 className="text-3xl font-extrabold tracking-tight">{title}</h1>;
}

export function Empty({ text }) {
  return (
    <div className="rounded-2xl bg-white p-8 text-center mt-4">{text}</div>
  );
}
