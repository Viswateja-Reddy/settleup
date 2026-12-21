import { cn, getAvatarColor, getInitials } from '../../utils/format';

interface MemberAvatarProps {
  name: string;
  seed?: string | number;
  size?: 'sm' | 'md' | 'lg';
  className?: string;
}

const SIZE_CLASSES = {
  sm: 'h-7 w-7 text-xs',
  md: 'h-9 w-9 text-sm',
  lg: 'h-11 w-11 text-base',
};

export function MemberAvatar({ name, seed, size = 'md', className }: MemberAvatarProps) {
  return (
    <div
      title={name}
      className={cn(
        'inline-flex shrink-0 items-center justify-center rounded-full font-semibold ring-2 ring-white',
        SIZE_CLASSES[size],
        getAvatarColor(seed ?? name),
        className
      )}
    >
      {getInitials(name)}
    </div>
  );
}
