import {
  addDays,
  dayOfWeekIso,
  daysBetween,
  daysInMonth,
  fromEpochDay,
  localDateTimeToMillis,
  makeIsoDate,
  parseIsoDate,
  shiftYearMonth,
  toEpochDay,
} from './dateUtils';
import {
  RecurrenceEndType,
  RecurrenceFrequency,
  type CalendarCategory,
  type CalendarEvent,
  type EventOccurrence,
  type IsoDate,
} from './models';

const MAX_SAFETY_ITERATIONS = 5000;

export function expandEvents(
  events: CalendarEvent[],
  categoriesById: Map<number, CalendarCategory>,
  rangeStart: IsoDate,
  rangeEnd: IsoDate
): EventOccurrence[] {
  if (rangeEnd < rangeStart) return [];
  const result: EventOccurrence[] = [];

  for (const event of events) {
    const category = categoriesById.get(event.categoryId);
    if (category && !category.isVisible) continue;
    const catName = category?.name ?? 'Personal';
    const catColor = category?.colorArgb ?? 0xff3949ab;
    result.push(...expandSingleEvent(event, catName, catColor, rangeStart, rangeEnd));
  }

  result.sort((a, b) => {
    if (a.occurrenceDate !== b.occurrenceDate) {
      return a.occurrenceDate < b.occurrenceDate ? -1 : 1;
    }
    if (a.isAllDay !== b.isAllDay) return a.isAllDay ? -1 : 1;
    if (a.startMillis !== b.startMillis) return a.startMillis - b.startMillis;
    return a.title.localeCompare(b.title);
  });

  return result;
}

export function expandSingleEvent(
  event: CalendarEvent,
  categoryName: string,
  categoryColorArgb: number,
  rangeStart: IsoDate,
  rangeEnd: IsoDate
): EventOccurrence[] {
  const rule = event.recurrenceRule;
  const spanDays = Math.max(0, daysBetween(event.startDate, event.endDate));

  if (!rule || rule.frequency === RecurrenceFrequency.NONE) {
    if (event.endDate < rangeStart || event.startDate > rangeEnd) return [];
    const visibleStart = event.startDate < rangeStart ? rangeStart : event.startDate;
    const visibleEnd = event.endDate > rangeEnd ? rangeEnd : event.endDate;
    const startMillis = localDateTimeToMillis(event.startDate, event.isAllDay ? '00:00' : event.startTime);
    const endMillis = localDateTimeToMillis(event.endDate, event.isAllDay ? '23:59' : event.endTime);

    const out: EventOccurrence[] = [];
    let day = visibleStart;
    while (day <= visibleEnd) {
      out.push({
        eventId: event.id,
        title: event.title,
        description: event.description,
        location: event.location,
        occurrenceDate: day,
        startDate: event.startDate,
        startTime: event.isAllDay ? '00:00' : event.startTime,
        endDate: event.endDate,
        endTime: event.isAllDay ? '23:59' : event.endTime,
        startMillis,
        endMillis,
        isAllDay: event.isAllDay,
        categoryId: event.categoryId,
        categoryName,
        categoryColorArgb,
        isRecurring: false,
        isHoliday: false,
        reminderMinutes: event.reminderMinutes,
      });
      day = addDays(day, 1);
    }
    return out;
  }

  if (event.startDate > rangeEnd) return [];

  const interval = Math.max(1, rule.interval);
  const untilDate =
    rule.endType === RecurrenceEndType.UNTIL_DATE && rule.untilEpochDay !== null
      ? fromEpochDay(rule.untilEpochDay)
      : null;
  const maxCount =
    rule.endType === RecurrenceEndType.COUNT && rule.count !== null
      ? Math.max(1, rule.count)
      : Number.MAX_SAFE_INTEGER;
  const effectiveEnd = untilDate && untilDate < rangeEnd ? untilDate : rangeEnd;
  const exceptions = new Set(rule.exceptionEpochDays);

  // Pull back scan start by spanDays so multi-day recurring events starting slightly before rangeStart still appear
  const scanStart = addDays(rangeStart, -spanDays);
  const occurrenceStartDates: IsoDate[] = [];

  if (rule.frequency === RecurrenceFrequency.DAILY) {
    let current = event.startDate;
    let generatedCount = 0;
    if (current < scanStart && rule.endType !== RecurrenceEndType.COUNT) {
      const gap = daysBetween(current, scanStart);
      const steps = Math.max(0, Math.floor(gap / interval));
      current = addDays(current, steps * interval);
      while (current < scanStart) current = addDays(current, interval);
    }
    let iter = 0;
    while (current <= effectiveEnd && generatedCount < maxCount && iter < MAX_SAFETY_ITERATIONS) {
      iter++;
      if (!exceptions.has(toEpochDay(current))) {
        generatedCount++;
        if (current >= scanStart) occurrenceStartDates.push(current);
      }
      current = addDays(current, interval);
    }
  } else if (rule.frequency === RecurrenceFrequency.WEEKLY || rule.frequency === RecurrenceFrequency.CUSTOM) {
    const targetDays = new Set(rule.daysOfWeek.length > 0 ? rule.daysOfWeek : [dayOfWeekIso(event.startDate)]);
    const startDow = dayOfWeekIso(event.startDate);
    const startWeekMonday = addDays(event.startDate, -(startDow - 1));
    let weekOffset = 0;
    let generatedCount = 0;
    let iter = 0;

    if (rule.endType !== RecurrenceEndType.COUNT && addDays(startWeekMonday, 6) < scanStart) {
      const weeksBetween = Math.floor(daysBetween(startWeekMonday, scanStart) / 7);
      const steps = Math.max(0, Math.floor(weeksBetween / interval));
      weekOffset = steps * interval;
    }

    outer: while (iter < MAX_SAFETY_ITERATIONS) {
      iter++;
      const weekStart = addDays(startWeekMonday, weekOffset * 7);
      if (weekStart > effectiveEnd) break;

      for (let d = 0; d < 7; d++) {
        const candidate = addDays(weekStart, d);
        if (candidate < event.startDate) continue;
        if (candidate > effectiveEnd) break outer;
        if (targetDays.has(dayOfWeekIso(candidate)) && !exceptions.has(toEpochDay(candidate))) {
          generatedCount++;
          if (generatedCount > maxCount) break outer;
          if (candidate >= scanStart) occurrenceStartDates.push(candidate);
        }
      }
      weekOffset += interval;
    }
  } else if (rule.frequency === RecurrenceFrequency.MONTHLY) {
    const s = parseIsoDate(event.startDate);
    let monthOffset = 0;
    let generatedCount = 0;
    if (rule.endType !== RecurrenceEndType.COUNT && event.startDate < scanStart) {
      const r = parseIsoDate(scanStart);
      const monthsBetween = (r.year - s.year) * 12 + (r.month - s.month);
      const steps = Math.max(0, Math.floor(monthsBetween / interval) - 1);
      monthOffset = steps * interval;
    }
    let iter = 0;
    while (iter < MAX_SAFETY_ITERATIONS) {
      iter++;
      const { year, month } = shiftYearMonth(s.year, s.month, monthOffset);
      const clampedDom = Math.min(s.day, daysInMonth(year, month));
      const candidate = makeIsoDate(year, month, clampedDom);
      if (candidate > effectiveEnd) break;
      if (candidate >= event.startDate && !exceptions.has(toEpochDay(candidate))) {
        generatedCount++;
        if (generatedCount > maxCount) break;
        if (candidate >= scanStart) occurrenceStartDates.push(candidate);
      }
      monthOffset += interval;
    }
  } else if (rule.frequency === RecurrenceFrequency.YEARLY) {
    const s = parseIsoDate(event.startDate);
    let yearOffset = 0;
    let generatedCount = 0;
    let iter = 0;
    while (iter < MAX_SAFETY_ITERATIONS) {
      iter++;
      const targetYear = s.year + yearOffset * interval;
      const candidate = makeIsoDate(targetYear, s.month, Math.min(s.day, daysInMonth(targetYear, s.month)));
      if (candidate > effectiveEnd) break;
      if (candidate >= event.startDate && !exceptions.has(toEpochDay(candidate))) {
        generatedCount++;
        if (generatedCount > maxCount) break;
        if (candidate >= scanStart) occurrenceStartDates.push(candidate);
      }
      yearOffset++;
    }
  }

  const out: EventOccurrence[] = [];
  for (const occStartDate of occurrenceStartDates) {
    const occEndDate = addDays(occStartDate, spanDays);
    const startMillis = localDateTimeToMillis(occStartDate, event.isAllDay ? '00:00' : event.startTime);
    const endMillis = localDateTimeToMillis(occEndDate, event.isAllDay ? '23:59' : event.endTime);

    for (let dayOffset = 0; dayOffset <= spanDays; dayOffset++) {
      const day = addDays(occStartDate, dayOffset);
      if (day >= rangeStart && day <= rangeEnd) {
        out.push({
          eventId: event.id,
          title: event.title,
          description: event.description,
          location: event.location,
          occurrenceDate: day,
          startDate: occStartDate,
          startTime: event.isAllDay ? '00:00' : event.startTime,
          endDate: occEndDate,
          endTime: event.isAllDay ? '23:59' : event.endTime,
          startMillis,
          endMillis,
          isAllDay: event.isAllDay,
          categoryId: event.categoryId,
          categoryName,
          categoryColorArgb,
          isRecurring: true,
          isHoliday: false,
          reminderMinutes: event.reminderMinutes,
        });
      }
    }
  }
  return out;
}
