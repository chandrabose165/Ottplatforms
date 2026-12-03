let razorpayScriptPromise = null

export function loadRazorpayScript() {
  if (typeof window !== 'undefined' && typeof window.Razorpay === 'function') {
    return Promise.resolve(true)
  }
  if (razorpayScriptPromise) {
    return razorpayScriptPromise
  }
  razorpayScriptPromise = new Promise((resolve) => {
    const existing = document.querySelector('script[src*="checkout.razorpay.com/v1/checkout.js"]')
    if (existing) {
      existing.addEventListener('load', () => {
        const ok = typeof window.Razorpay === 'function'
        if (!ok) razorpayScriptPromise = null
        resolve(ok)
      }, { once: true })
      existing.addEventListener('error', () => {
        razorpayScriptPromise = null
        resolve(false)
      }, { once: true })
      setTimeout(() => {
        const ok = typeof window.Razorpay === 'function'
        if (!ok) razorpayScriptPromise = null
        resolve(ok)
      }, 4000)
      return
    }
    const script = document.createElement('script')
    script.src = 'https://checkout.razorpay.com/v1/checkout.js'
    script.async = true
    script.onload = () => {
      const ok = typeof window.Razorpay === 'function'
      if (!ok) razorpayScriptPromise = null
      resolve(ok)
    }
    script.onerror = () => {
      razorpayScriptPromise = null
      resolve(false)
    }
    document.head.appendChild(script)
  })
  return razorpayScriptPromise
}

export function buildRazorpayOptions(session, { onSuccess, onDismiss, settledRef }) {
  const settled = settledRef || { current: false }
  const contact = session.customerContact ? String(session.customerContact).trim() : ''
  const email = session.customerEmail ? String(session.customerEmail).trim() : ''
  const prefill = {
    name: session.customerName || '',
    email,
  }
  if (contact) {
    prefill.contact = contact
  }

  const options = {
    key: session.keyId,
    name: session.brandName || 'Cineflick',
    description: session.description || session.planName || session.mediaTitle || 'Cineflick Payment',
    currency: session.currency || 'INR',
    prefill,
    config: {
      display: {
        blocks: {
          upi_qr: {
            name: 'UPI QR',
            instruments: [
              {
                method: 'upi',
                flows: ['qr', 'collect', 'intent'],
              },
            ],
          },
        },
        sequence: ['block.upi_qr'],
        preferences: {
          show_default_blocks: true,
        },
      },
    },
    notes: {
      transactionId: session.transactionId,
    },
    theme: {
      color: '#2563eb',
    },
    modal: {
      ondismiss: () => {
        if (!settled.current) {
          onDismiss?.()
        }
      },
    },
    handler: (response) => {
      settled.current = true
      onSuccess?.(response)
    },
  }

  if (contact && email) {
    options.readonly = {
      contact: true,
      email: true,
    }
  }

  if (session.flowType === 'SUBSCRIPTION' && session.razorpaySubscriptionId) {
    options.subscription_id = session.razorpaySubscriptionId
  } else if (session.razorpayOrderId) {
    options.order_id = session.razorpayOrderId
    options.amount = session.amountPaise
  }
  return options
}

export async function openRazorpayCheckout(session, { onSuccess, onFailure, onDismiss }) {
  const loaded = await loadRazorpayScript()
  if (!loaded || typeof window.Razorpay !== 'function') {
    onFailure?.(new Error('Unable to load Razorpay Checkout SDK. Check your internet connection.'))
    return null
  }

  const settledRef = { current: false }
  const options = buildRazorpayOptions(session, { onSuccess, onDismiss, settledRef })
  const rzp = new window.Razorpay(options)
  rzp.on('payment.failed', (failureEvt) => {
    settledRef.current = true
    const err = failureEvt?.error || {}
    onFailure?.({
      message: err.description || err.reason || 'Payment failed',
      code: err.code,
      paymentId: err.metadata?.payment_id || null,
      orderId: err.metadata?.order_id || null,
    })
  })
  rzp.open()
  return rzp
}
