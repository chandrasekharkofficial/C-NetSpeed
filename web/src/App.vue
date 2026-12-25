<template>
  <main class="app">
    <header>
      <div class="brand">
        <span class="logo">N</span>
        <span>NetSpeed</span>
      </div>
      <span class="status">● Monitoring</span>
    </header>

    <section class="speed-card">
      <p class="muted">LIVE NETWORK SPEED</p>
      <h1>0.0 <small>KB/s</small></h1>
      <div class="speed-info">
        <span>↓ Download</span>
        <span>↑ Upload</span>
      </div>
      <div class="divider"></div>
      <p class="muted">Waiting for network activity...</p>
    </section>

    <h3>Today's Usage</h3>

    <section class="usage-grid">
      <div class="usage-card">
        <span>▥ Mobile Data</span>
        <h2>0.00 GB</h2>
      </div>
      <div class="usage-card">
        <span>◉ Wi-Fi</span>
        <h2>0.00 GB</h2>
      </div>
    </section>

    <h3>Quick Access</h3>

    <section class="quick-grid">
      <div>◉<small>Speed Test</small></div>
      <div>▤<small>Usage Details</small></div>
      <div>◷<small>History</small></div>
      <div>⚙<small>Settings</small></div>
    </section>

    <footer>NetSpeed · Network Monitor</footer>
  </main>
</template>
