import { Star } from 'lucide-react';
import { starsFor } from '@/lib/piano/score';
import { cn } from '@/lib/utils';

type StarsProps = {
    score: number;
    className?: string;
};

export default function Stars({ score, className }: StarsProps) {
    const earned = starsFor(score);

    return (
        <span
            className={cn('inline-flex gap-0.5', className)}
            role="img"
            aria-label={`${earned} / 3 yulduz`}
        >
            {[1, 2, 3].map((star) => (
                <Star
                    key={star}
                    className={cn(
                        'size-4',
                        star <= earned
                            ? 'fill-amber-400 text-amber-400'
                            : 'text-muted-foreground/40',
                    )}
                />
            ))}
        </span>
    );
}
