import { Link, usePage } from '@inertiajs/react';
import { Piano } from 'lucide-react';
import { dashboard, home, login } from '@/routes';

export default function SiteHeader() {
    const { auth, name } = usePage().props;

    return (
        <header className="flex items-center justify-between gap-4 border-b px-4 py-2">
            <Link
                href={home()}
                className="flex items-center gap-2 text-sm font-semibold"
            >
                <span className="flex size-7 items-center justify-center rounded-md bg-primary text-primary-foreground">
                    <Piano className="size-4" />
                </span>
                {name}
            </Link>
            <nav className="flex items-center gap-1 text-sm">
                <Link
                    href={auth.user ? dashboard() : login()}
                    className="rounded-md px-3 py-1.5 text-muted-foreground hover:bg-accent hover:text-accent-foreground"
                >
                    {auth.user ? 'Kabinet' : 'Kirish'}
                </Link>
            </nav>
        </header>
    );
}
