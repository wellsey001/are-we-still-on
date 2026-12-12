package com.wellsey.stillon.data

import android.content.Context
import com.wellsey.stillon.calendar.Calendars

/** The things you can do to a plan, shared by the app's buttons and the notification buttons. */
object PlanActions {
    fun keep(plan: Plan) {
        PlanStore.update(plan.id) { it.copy(review = Review.Kept) }
    }

    fun dismiss(ctx: Context, plan: Plan) {
        PlanStore.update(plan.id) { it.copy(review = Review.Dismissed) }
    }

    fun undoDismiss(plan: Plan) {
        PlanStore.update(plan.id) { it.copy(review = plan.review) }
    }

    /** Adds the plan to the calendar (and keeps it). Returns false if it couldn't. */
    fun addToCalendar(ctx: Context, plan: Plan): Boolean {
        if (plan.eventId != null) {
            keep(plan)
            return true
        }
        val eventId = Calendars.add(ctx, plan) ?: return false
        PlanStore.update(plan.id) { it.copy(eventId = eventId, review = Review.Kept) }
        return true
    }

    fun removeFromCalendar(ctx: Context, plan: Plan) {
        plan.eventId?.let { Calendars.delete(ctx, it) }
        PlanStore.update(plan.id) { it.copy(eventId = null) }
    }

    fun setStatus(plan: Plan, status: Status) {
        PlanStore.update(plan.id) { it.copy(status = status, note = if (status == Status.On) null else it.note) }
    }

    /** Saves an edit and moves the calendar event to match. */
    fun edit(ctx: Context, plan: Plan, change: (Plan) -> Plan) {
        val updated = PlanStore.update(plan.id, change) ?: return
        if (updated.eventId != null) Calendars.update(ctx, updated)
    }

    /**
     * The plan clashed with something in your calendar and you chose "Replace": that event becomes
     * this plan. Anything else found for this time is ignored from now on.
     */
    fun replaceClash(ctx: Context, plan: Plan): Boolean {
        val clash = plan.clash ?: return false
        if (!Calendars.overwrite(ctx, clash.eventId, plan)) return false
        PlanStore.update(plan.id) { it.copy(eventId = clash.eventId, clash = null, review = Review.Kept) }
        Settled.settle(plan.date, plan.time)
        return true
    }

    /** "Ignore": keep your calendar as it is, bin this plan, and ignore anything else for this time. */
    fun ignoreClash(plan: Plan) {
        PlanStore.update(plan.id) { it.copy(clash = null, review = Review.Dismissed) }
        Settled.settle(plan.date, plan.time)
    }

    fun delete(ctx: Context, plan: Plan) {
        PlanStore.remove(plan.id)
    }
}
