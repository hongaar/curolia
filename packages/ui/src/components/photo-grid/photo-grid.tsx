import { Check, GripVertical, MoreHorizontal } from "lucide-react";
import type * as React from "react";

import { cn } from "../../lib/utils";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuTrigger,
} from "../dropdown-menu";
import styles from "./photo-grid.module.css";
import { usePhotoGridDrag } from "./use-photo-grid-drag";

function reorderItems<T>(items: T[], fromIndex: number, toIndex: number): T[] {
  if (fromIndex === toIndex) return items;
  const next = [...items];
  const [moved] = next.splice(fromIndex, 1);
  if (!moved) return items;
  next.splice(toIndex, 0, moved);
  return next;
}

export type PhotoGridSortableRenderContext = {
  isDragging: boolean;
  isDropTarget: boolean;
  dragHandle: React.ReactNode;
};

type PhotoGridStaticProps = React.ComponentProps<"div"> & {
  children: React.ReactNode;
  items?: never;
  getItemId?: never;
  onReorder?: never;
  disabled?: never;
  sortable?: never;
  renderItem?: never;
};

type PhotoGridSortableProps<T> = Omit<
  React.ComponentProps<"div">,
  "children"
> & {
  items: T[];
  getItemId: (item: T) => string;
  onReorder: (items: T[]) => void;
  renderItem: (item: T, ctx: PhotoGridSortableRenderContext) => React.ReactNode;
  sortable?: boolean;
  disabled?: boolean;
  children?: never;
};

function isSortableProps<T>(
  props: PhotoGridStaticProps | PhotoGridSortableProps<T>,
): props is PhotoGridSortableProps<T> {
  return (
    props.items !== undefined &&
    props.getItemId !== undefined &&
    props.onReorder !== undefined &&
    props.renderItem !== undefined
  );
}

function SortablePhotoGrid<T>({
  className,
  items,
  getItemId,
  onReorder,
  disabled = false,
  sortable = items.length > 1,
  renderItem,
  ...rest
}: PhotoGridSortableProps<T>) {
  const { gridRef, dragIndex, overIndex, handleProps } = usePhotoGridDrag(
    (from, to) => onReorder(reorderItems(items, from, to)),
  );

  return (
    <div
      ref={gridRef}
      data-slot="photo-grid"
      className={cn(styles.grid, styles.gridSortable, className)}
      {...rest}
    >
      {items.map((item, index) => {
        const isDragging = dragIndex === index;
        const isDropTarget = overIndex === index;
        const dragHandle = sortable ? (
          <button
            type="button"
            className={styles.dragHandle}
            disabled={disabled}
            aria-label="Drag to reorder"
            title="Drag to reorder"
            {...handleProps(index)}
          >
            <GripVertical className={styles.actionButtonIcon} aria-hidden />
          </button>
        ) : null;

        return (
          <div
            key={getItemId(item)}
            className={cn(
              styles.sortableItem,
              isDragging && styles.sortableItemDragging,
              isDropTarget && styles.sortableItemOver,
            )}
          >
            {renderItem(item, { isDragging, isDropTarget, dragHandle })}
          </div>
        );
      })}
    </div>
  );
}

export function PhotoGrid<T>(
  props: PhotoGridStaticProps | PhotoGridSortableProps<T>,
) {
  if (isSortableProps(props)) return <SortablePhotoGrid {...props} />;

  const { className, children, ...rest } = props;
  return (
    <div
      data-slot="photo-grid"
      className={cn(styles.grid, className)}
      {...rest}
    >
      {children}
    </div>
  );
}

export function PhotoGridThumb({
  children,
  dragHandle,
  menu,
  badges,
  className,
}: {
  children: React.ReactNode;
  /** Shown at the top left; pass the handle from `renderItem`. */
  dragHandle?: React.ReactNode;
  /** Shown at the top right; a `PhotoGridMenu`. */
  menu?: React.ReactNode;
  /** Shown at the bottom left; one or more `PhotoGridBadge`. */
  badges?: React.ReactNode;
  className?: string;
}) {
  return (
    <div className={cn(styles.thumb, className)}>
      {children}
      {dragHandle || menu ? (
        <div className={styles.controls}>
          {dragHandle}
          {menu ? <div className={styles.controlsEnd}>{menu}</div> : null}
        </div>
      ) : null}
      {badges ? <div className={styles.badges}>{badges}</div> : null}
    </div>
  );
}

/** Overflow menu for one photo; children are `DropdownMenuItem`s. */
export function PhotoGridMenu({
  children,
  disabled,
  ariaLabel = "Photo options",
}: {
  children: React.ReactNode;
  disabled?: boolean;
  ariaLabel?: string;
}) {
  return (
    <DropdownMenu>
      <DropdownMenuTrigger
        type="button"
        className={styles.actionButton}
        disabled={disabled}
        aria-label={ariaLabel}
        title={ariaLabel}
      >
        <MoreHorizontal className={styles.actionButtonIcon} aria-hidden />
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end">{children}</DropdownMenuContent>
    </DropdownMenu>
  );
}

/** Small label on a photo, such as "Cover". */
export function PhotoGridBadge({
  icon,
  children,
}: {
  icon?: React.ReactNode;
  children: React.ReactNode;
}) {
  return (
    <span className={styles.badge}>
      {icon}
      {children}
    </span>
  );
}

export function PhotoGridPlaceholder({
  children,
  className,
}: {
  children: React.ReactNode;
  className?: string;
}) {
  return <div className={cn(styles.placeholder, className)}>{children}</div>;
}

export type PhotoGridPickerTileProps = {
  src: string;
  alt?: string;
  selected?: boolean;
  onSelect: () => void;
  disabled?: boolean;
  footer?: React.ReactNode;
  className?: string;
};

export function PhotoGridPickerTile({
  src,
  alt = "",
  selected = false,
  onSelect,
  disabled = false,
  footer,
  className,
}: PhotoGridPickerTileProps) {
  return (
    <button
      type="button"
      className={cn(
        styles.pickerTile,
        selected && styles.pickerTileSelected,
        className,
      )}
      aria-pressed={selected}
      aria-label={alt || undefined}
      disabled={disabled}
      onClick={onSelect}
    >
      <img
        src={src}
        alt={alt}
        className={styles.pickerImage}
        draggable={false}
      />
      <span className={styles.pickerCheckbox} aria-hidden>
        {selected ? (
          <Check className={styles.pickerCheckboxIcon} strokeWidth={3} />
        ) : null}
      </span>
      {footer ? <span className={styles.pickerFooter}>{footer}</span> : null}
    </button>
  );
}
