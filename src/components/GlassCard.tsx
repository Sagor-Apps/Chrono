import React from 'react';

export type GlassTint =
  | 'surface-low'
  | 'surface'
  | 'surface-container'
  | 'primary'
  | 'secondary'
  | 'tertiary'
  | 'error'
  | 'none';

const TINT_CLASS: Record<GlassTint, string> = {
  'surface-low': 'bg-surface-low/88',
  surface: 'bg-surface/90',
  'surface-container': 'bg-surface-container/86',
  primary: 'bg-primary-container/75',
  secondary: 'bg-secondary-container/75',
  tertiary: 'bg-tertiary-container/75',
  error: 'bg-error-container/80',
  none: '',
};

interface GlassCardProps extends React.HTMLAttributes<HTMLDivElement> {
  tint?: GlassTint;
  interactive?: boolean;
}

export const GlassCard: React.FC<GlassCardProps> = ({
  tint = 'surface-low',
  interactive = false,
  className = '',
  children,
  onClick,
  ...rest
}) => {
  const isClickable = interactive || Boolean(onClick);
  return (
    <div
      onClick={onClick}
      role={isClickable ? 'button' : undefined}
      tabIndex={isClickable ? 0 : undefined}
      onKeyDown={
        isClickable
          ? (e) => {
              if ((e.key === 'Enter' || e.key === ' ') && onClick) {
                e.preventDefault();
                onClick(e as unknown as React.MouseEvent<HTMLDivElement>);
              }
            }
          : undefined
      }
      className={`glass-card rounded-[24px] text-on-surface ${TINT_CLASS[tint]} ${
        isClickable
          ? 'cursor-pointer transition-colors duration-150 hover:bg-surface/95 active:scale-[0.995] focus:outline-none focus-visible:ring-2 focus-visible:ring-primary/50'
          : ''
      } ${className}`}
      {...rest}
    >
      {children}
    </div>
  );
};
