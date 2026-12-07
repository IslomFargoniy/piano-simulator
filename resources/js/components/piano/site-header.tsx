import { Link, usePage } from '@inertiajs/react';
import { Piano } from 'lucide-react';
import { cn } from '@/lib/utils';
import { dashboard, home, login } from '@/routes';
import { index as songsIndex } from '@/routes/songs';

const LINK_CLASS =
    'rounded-md px-3 py-1.5 text-muted-foreground hover:bg-accent hover:text-accent-foreground';
const ACTIVE_CLASS = 'bg-accent text-accent-foreground';

export default function SiteHeader() {
    const { auth, name } = usePage().props;
    const { url } = usePage();
    const onSongs = url.startsWith('/songs');

    return (
        <header className="flex items-center justify-between gap-2 border-b px-4 py-2">
            <Link
                href={home()}
                className="flex items-center gap-2 text-sm font-semibold"
            >
                <span className="flex size-7 items-center justify-center rounded-md bg-primary text-primary-foreground">
                    <Piano className="size-4" />
                </span>
                <span className="hidden sm:inline">{name}</span>
            </Link>
            <nav className="flex items-center gap-1 text-sm">
                <Link
                    href={home()}
                    className={cn(LINK_CLASS, url === '/' && ACTIVE_CLASS)}
                >
                    Pianino
                </Link>
                <Link
                    href={songsIndex()}
                    className={cn(LINK_CLASS, onSongs && ACTIVE_CLASS)}
                >
                    Qo‘shiqlar
                </Link>
                <Link
                    href={auth.user ? dashboard() : login()}
                    className={LINK_CLASS}
                >
                    {auth.user ? 'Kabinet' : 'Kirish'}
                </Link>
            </nav>
        </header>
    );
}
