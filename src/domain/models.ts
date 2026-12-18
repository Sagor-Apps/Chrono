export const APP_VERSION = '1.0.2';

export type IsoDate = string; // YYYY-MM-DD
export type IsoTime = string; // HH:mm
export type IsoDayOfWeek = 1 | 2 | 3 | 4 | 5 | 6 | 7; // 1 = Mon .. 7 = Sun

export enum WeekStartDay {
  SATURDAY = 'SATURDAY',
  SUNDAY = 'SUNDAY',
  MONDAY = 'MONDAY',
}

export const WEEK_START_OPTIONS: { value: WeekStartDay; label: string; isoDow: IsoDayOfWeek }[] = [
  { value: WeekStartDay.SATURDAY, label: 'Saturday', isoDow: 6 },
  { value: WeekStartDay.SUNDAY, label: 'Sunday', isoDow: 7 },
  { value: WeekStartDay.MONDAY, label: 'Monday', isoDow: 1 },
];

export enum ThemeMode {
  SYSTEM = 'SYSTEM',
  LIGHT = 'LIGHT',
  DARK = 'DARK',
  AMOLED = 'AMOLED',
}

export const THEME_MODE_OPTIONS: { value: ThemeMode; label: string }[] = [
  { value: ThemeMode.SYSTEM, label: 'System Default' },
  { value: ThemeMode.LIGHT, label: 'Light' },
  { value: ThemeMode.DARK, label: 'Dark' },
  { value: ThemeMode.AMOLED, label: 'AMOLED Black' },
];

export enum AccentPreset {
  CORAL_INDIGO = 'CORAL_INDIGO',
  SAGE_EMERALD = 'SAGE_EMERALD',
  AMBER_OCHRE = 'AMBER_OCHRE',
  COBALT_AZURE = 'COBALT_AZURE',
  PLUM_ROSE = 'PLUM_ROSE',
}

export interface AccentPresetMeta {
  value: AccentPreset;
  displayName: string;
  primaryHex: string;
  secondaryHex: string;
}

export const ACCENT_PRESETS: AccentPresetMeta[] = [
  { value: AccentPreset.CORAL_INDIGO, displayName: 'Indigo & Coral', primaryHex: '#3949AB', secondaryHex: '#FF6B4A' },
  { value: AccentPreset.SAGE_EMERALD, displayName: 'Forest Sage', primaryHex: '#1B7A5E', secondaryHex: '#4CA88B' },
  { value: AccentPreset.AMBER_OCHRE, displayName: 'Warm Ochre', primaryHex: '#B85D19', secondaryHex: '#E68A3C' },
  { value: AccentPreset.COBALT_AZURE, displayName: 'Cobalt Sky', primaryHex: '#1565C0', secondaryHex: '#42A5F5' },
  { value: AccentPreset.PLUM_ROSE, displayName: 'Plum Rose', primaryHex: '#7B2D6F', secondaryHex: '#D9659A' },
];

export enum SecondaryCalendarType {
  NONE = 'NONE',
  HIJRI = 'HIJRI',
  BANGLA = 'BANGLA',
}

export const SECONDARY_CALENDAR_OPTIONS: { value: SecondaryCalendarType; label: string }[] = [
  { value: SecondaryCalendarType.NONE, label: 'None' },
  { value: SecondaryCalendarType.HIJRI, label: 'Hijri (Islamic)' },
  { value: SecondaryCalendarType.BANGLA, label: 'Bangla (Solar)' },
];

export enum CalendarViewType {
  MONTH = 'MONTH',
  WEEK = 'WEEK',
  DAY = 'DAY',
  YEAR = 'YEAR',
}

export const CALENDAR_VIEW_OPTIONS: { value: CalendarViewType; label: string }[] = [
  { value: CalendarViewType.MONTH, label: 'Month' },
  { value: CalendarViewType.WEEK, label: 'Week' },
  { value: CalendarViewType.DAY, label: 'Day' },
  { value: CalendarViewType.YEAR, label: 'Year' },
];

export enum TaskPriority {
  LOW = 'LOW',
  MEDIUM = 'MEDIUM',
  HIGH = 'HIGH',
}

export const TASK_PRIORITY_OPTIONS: { value: TaskPriority; label: string; rank: number }[] = [
  { value: TaskPriority.LOW, label: 'Low', rank: 0 },
  { value: TaskPriority.MEDIUM, label: 'Medium', rank: 1 },
  { value: TaskPriority.HIGH, label: 'High', rank: 2 },
];

export enum RecurrenceFrequency {
  NONE = 'NONE',
  DAILY = 'DAILY',
  WEEKLY = 'WEEKLY',
  MONTHLY = 'MONTHLY',
  YEARLY = 'YEARLY',
  CUSTOM = 'CUSTOM',
}

export const RECURRENCE_FREQUENCY_OPTIONS: { value: RecurrenceFrequency; label: string }[] = [
  { value: RecurrenceFrequency.NONE, label: 'Does not repeat' },
  { value: RecurrenceFrequency.DAILY, label: 'Daily' },
  { value: RecurrenceFrequency.WEEKLY, label: 'Weekly' },
  { value: RecurrenceFrequency.MONTHLY, label: 'Monthly' },
  { value: RecurrenceFrequency.YEARLY, label: 'Yearly' },
  { value: RecurrenceFrequency.CUSTOM, label: 'Custom' },
];

export enum RecurrenceEndType {
  NEVER = 'NEVER',
  COUNT = 'COUNT',
  UNTIL_DATE = 'UNTIL_DATE',
}

export const RECURRENCE_END_OPTIONS: { value: RecurrenceEndType; label: string }[] = [
  { value: RecurrenceEndType.NEVER, label: 'Never' },
  { value: RecurrenceEndType.COUNT, label: 'After occurrences' },
  { value: RecurrenceEndType.UNTIL_DATE, label: 'On date' },
];

export interface RecurrenceRule {
  frequency: RecurrenceFrequency;
  interval: number;
  daysOfWeek: IsoDayOfWeek[];
  endType: RecurrenceEndType;
  count: number | null;
  untilEpochDay: number | null;
  exceptionEpochDays: number[];
}

export interface CalendarCategory {
  id: number;
  name: string;
  colorArgb: number;
  isVisible: boolean;
  isDefault: boolean;
}

export interface CalendarEvent {
  id: number;
  title: string;
  description: string;
  location: string;
  startDate: IsoDate;
  startTime: IsoTime;
  endDate: IsoDate;
  endTime: IsoTime;
  isAllDay: boolean;
  zoneId: string;
  categoryId: number;
  recurrenceRule: RecurrenceRule | null;
  reminderMinutes: number[];
  createdAtMillis: number;
  updatedAtMillis: number;
}

export interface EventOccurrence {
  eventId: number;
  title: string;
  description: string;
  location: string;
  occurrenceDate: IsoDate;
  startDate: IsoDate;
  startTime: IsoTime;
  endDate: IsoDate;
  endTime: IsoTime;
  startMillis: number;
  endMillis: number;
  isAllDay: boolean;
  categoryId: number;
  categoryName: string;
  categoryColorArgb: number;
  isRecurring: boolean;
  isHoliday: boolean;
  reminderMinutes: number[];
}

export interface CalendarTask {
  id: number;
  title: string;
  notes: string;
  dueDate: IsoDate;
  dueTime: IsoTime | null;
  priority: TaskPriority;
  isCompleted: boolean;
  categoryId: number;
  categoryColorArgb: number;
  reminderMinutesBefore: number | null;
  createdAtMillis: number;
  updatedAtMillis: number;
}

export interface UserPreferences {
  themeMode: ThemeMode;
  accentPreset: AccentPreset;
  is24HourFormat: boolean;
  weekStartDay: WeekStartDay;
  defaultReminderMinutes: number;
  secondaryCalendar: SecondaryCalendarType;
  hijriOffsetDays: number;
  showOfflineHolidays: boolean;
}

export const DEFAULT_PREFERENCES: UserPreferences = {
  themeMode: ThemeMode.SYSTEM,
  accentPreset: AccentPreset.CORAL_INDIGO,
  is24HourFormat: false,
  weekStartDay: WeekStartDay.MONDAY,
  defaultReminderMinutes: 10,
  secondaryCalendar: SecondaryCalendarType.NONE,
  hijriOffsetDays: 0,
  showOfflineHolidays: true,
};

export const DEFAULT_CATEGORIES: CalendarCategory[] = [
  { id: 1, name: 'Personal', colorArgb: 0xff3949ab, isVisible: true, isDefault: true },
  { id: 2, name: 'Work', colorArgb: 0xff00897b, isVisible: true, isDefault: true },
  { id: 3, name: 'Birthday', colorArgb: 0xffe91e63, isVisible: true, isDefault: true },
  { id: 4, name: 'Holiday', colorArgb: 0xffff6b4a, isVisible: true, isDefault: true },
];

export const CATEGORY_COLOR_CHOICES: number[] = [
  0xff3949ab,
  0xff00897b,
  0xffe91e63,
  0xffff6b4a,
  0xff7b1fa2,
  0xff1e88e5,
  0xfff57c00,
  0xff43a047,
];

export enum WidgetThemeMode {
  SYSTEM = 'SYSTEM',
  LIGHT = 'LIGHT',
  DARK = 'DARK',
}

export enum WidgetNumberAlignment {
  CENTER = 'CENTER',
  START = 'START',
  END = 'END',
}

export interface WidgetConfig {
  opacity: number;
  themeMode: WidgetThemeMode;
  weekStartDay: WeekStartDay;
  glassBorder: boolean;
  showSecondaryDate: boolean;
  numberAlignment: WidgetNumberAlignment;
}

export const DEFAULT_WIDGET_CONFIG: WidgetConfig = {
  opacity: 0.88,
  themeMode: WidgetThemeMode.SYSTEM,
  weekStartDay: WeekStartDay.MONDAY,
  glassBorder: true,
  showSecondaryDate: true,
  numberAlignment: WidgetNumberAlignment.CENTER,
};

export type AppDestination =
  | 'dashboard'
  | 'english_calendar'
  | 'full_month'
  | 'agenda'
  | 'bangla_calendar'
  | 'hijri_calendar'
  | 'world_calendars'
  | 'holidays_moon'
  | 'date_calculator'
  | 'search'
  | 'widget_settings'
  | 'categories'
  | 'settings';
