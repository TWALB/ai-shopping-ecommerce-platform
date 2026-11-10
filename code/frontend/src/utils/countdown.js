/**
 * 倒计时格式化与本地递减。
 *
 * 服务端只下发「当前还剩多少秒」（payRemainingSeconds），前端在这个基数上
 * 按页面停留时间本地递减，不拿浏览器本地时间和下单时间相减——
 * 客户端时钟不准时，后者会算出「还没到点却显示已超时」。
 */

/** 把剩余秒数格式化成 mm:ss（超过 1 小时则为 h:mm:ss） */
export function formatCountdown(seconds) {
  const total = Math.max(0, Math.floor(Number(seconds) || 0))
  const pad = (n) => String(n).padStart(2, '0')
  const h = Math.floor(total / 3600)
  const m = Math.floor((total % 3600) / 60)
  const s = total % 60
  return h > 0 ? `${h}:${pad(m)}:${pad(s)}` : `${pad(m)}:${pad(s)}`
}

/** 剩余秒数是否进入「快超时」区间（默认最后 5 分钟），用于变色提醒 */
export function isUrgent(seconds, threshold = 300) {
  return seconds > 0 && seconds <= threshold
}
