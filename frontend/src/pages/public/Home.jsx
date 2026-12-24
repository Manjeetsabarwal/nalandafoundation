import { ArrowRight, LogIn, Store, UserPlus } from "lucide-react";
import { Link } from "react-router-dom";

const choices = [
    { to: "/login", icon: LogIn, eyebrow: "Already enrolled", title: "Student Login", copy: "Open your internship dashboard", tone: "orange" },
    { to: "/register", icon: UserPlus, eyebrow: "Start here", title: "Student Registration", copy: "Choose one topic and register", tone: "terracotta" },
    { to: "/register?source=cafe", icon: Store, eyebrow: "Assisted registration", title: "Cafe Login", copy: "Register students on behalf of your cafe", tone: "gold" },
];

function Home() {
    return (
        <main className="min-h-screen bg-[#f6efe5] px-5 py-8 text-stone-900 sm:px-10 sm:py-12">
            <section className="mx-auto flex min-h-[calc(100vh-6rem)] max-w-6xl flex-col justify-center">
                <div className="mb-10 flex flex-col items-center gap-5 text-center">
                    <img src="/nalanda-foundation-logo.png" alt="Nalanda Foundation" className="h-20 w-auto max-w-[24rem] object-contain sm:h-28" />
                    <div className="max-w-2xl">
                        <p className="text-xs font-bold uppercase tracking-[0.24em] text-orange-700">Nalanda Foundation internship programme</p>
                        <h1 className="mt-3 text-3xl font-black tracking-tight text-stone-950 sm:text-5xl">Your internship journey starts here.</h1>
                        <p className="mx-auto mt-4 max-w-xl text-sm leading-6 text-stone-600 sm:text-base">Choose the way you want to access the portal. The registration process is simple, secure and payment verified.</p>
                    </div>
                </div>
                <div className="grid gap-4 md:grid-cols-3">
                    {choices.map(({ to, icon: Icon, eyebrow, title, copy, tone }) => (
                        <Link key={to} to={to} className={`group relative overflow-hidden rounded-3xl border bg-[#fffdf9] p-6 shadow-[0_12px_40px_rgba(93,57,35,0.10)] transition hover:-translate-y-1 hover:shadow-[0_20px_55px_rgba(93,57,35,0.16)] ${tone === "terracotta" ? "border-orange-200" : tone === "gold" ? "border-amber-200" : "border-[#e6c8b4]"}`}>
                            <div className={`mb-9 grid h-14 w-14 place-items-center rounded-2xl ${tone === "terracotta" ? "bg-orange-50 text-orange-700" : tone === "gold" ? "bg-amber-50 text-amber-700" : "bg-[#fff0e5] text-[#b44c27]"}`}><Icon size={25} /></div>
                            <p className="text-xs font-bold uppercase tracking-[0.18em] text-stone-400">{eyebrow}</p>
                            <h2 className="mt-2 text-xl font-extrabold text-stone-950">{title}</h2>
                            <p className="mt-2 min-h-10 text-sm leading-5 text-stone-500">{copy}</p>
                            <span className="mt-7 inline-flex items-center gap-2 text-sm font-bold text-stone-900">Continue <ArrowRight size={16} className="transition group-hover:translate-x-1" /></span>
                        </Link>
                    ))}
                </div>
                <div className="mt-8 flex flex-wrap justify-center gap-x-7 gap-y-2 text-xs font-semibold text-stone-400">
                    <span>Payment verified</span><span>QR-verifiable documents</span><span>Three-month document validity</span>
                </div>
            </section>
        </main>
    );
}

export default Home;
