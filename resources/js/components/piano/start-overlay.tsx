import { Play } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Spinner } from '@/components/ui/spinner';
import type { PianoStatus } from '@/hooks/use-piano';

type StartOverlayProps = {
    status: PianoStatus;
    progress: number;
    onStart: () => void;
};

/**
 * Browsers only allow sound after a tap or click, so the piano opens behind
 * this screen: it shows sample loading, then a button that unlocks audio.
 */
export default function StartOverlay({
    status,
    progress,
    onStart,
}: StartOverlayProps) {
    if (status === 'started') {
        return null;
    }

    return (
        <div className="absolute inset-0 z-30 flex flex-col items-center justify-center gap-4 bg-background/80 p-6 text-center backdrop-blur-sm">
            {status === 'loading' && (
                <>
                    <Spinner className="size-6" />
                    <p className="text-sm text-muted-foreground">
                        Tovushlar yuklanmoqda… {Math.round(progress * 100)}%
                    </p>
                </>
            )}
            {status === 'ready' && (
                <>
                    <Button size="lg" onClick={onStart} autoFocus>
                        <Play />
                        Boshlash
                    </Button>
                    <p className="text-sm text-muted-foreground">
                        Tovushni yoqish uchun bosing
                    </p>
                </>
            )}
            {status === 'failed' && (
                <>
                    <p className="text-sm text-destructive">
                        Tovushlarni yuklab bo‘lmadi. Internetni tekshirib,
                        sahifani yangilang.
                    </p>
                    <Button
                        variant="outline"
                        onClick={() => window.location.reload()}
                    >
                        Qayta yuklash
                    </Button>
                </>
            )}
        </div>
    );
}
