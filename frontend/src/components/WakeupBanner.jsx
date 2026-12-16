import { useEffect, useState } from 'react';
import { subscribeSlowBackend } from '../api/client';

export function WakeupBanner() {
  const [waking, setWaking] = useState(false);

  useEffect(() => subscribeSlowBackend(setWaking), []);

  if (!waking) {
    return null;
  }

  return (
    <div className="wakeup-banner" role="status" aria-live="polite">
      <span className="spinner" aria-hidden="true" />
      <span>
        Waking up the Render backend service (free-tier instances can take 20–40 seconds on the first
        request)...
      </span>
    </div>
  );
}
