/// <reference types="vite/client" />
import { useEffect, useMemo, useRef, useState } from "react";

// Load all generated Android project files directly from disk
const rawProjectFiles = import.meta.glob(
  [
    "../settings.gradle.kts",
    "../build.gradle.kts",
    "../gradle.properties",
    "../app/build.gradle.kts",
    "../app/src/main/AndroidManifest.xml",
    "../app/src/main/res/drawable/ic_launcher.xml",
    "../app/src/main/java/com/zelwifi/doctor/**/*.kt",
    "../.github/workflows/build-apk.yml",
  ],
  { query: "?raw", import: "default", eager: true }
) as Record<string, string>;

interface ProjectFile {
  path: string;
  content: string;
}

interface NetInfo {
  ssid: string;
  bssid: string;
  rssi: number;
  freqMhz: number;
  channel: number;
  linkSpeedMbps: number;
  capabilities: string;
}

interface PingResult {
  host: string;
  sent: number;
  received: number;
  avgMs: number;
  lossPct: number;
}

interface IpInfo {
  ip: string;
  gateway: string;
  dns1: string;
  dns2: string;
}

interface Evidence {
  title: string;
  detail: string;
  severity: "INFO" | "WARN" | "ERROR";
}

interface DiagnosticReport {
  verdict: "HARDWARE_LIKELY" | "SOFTWARE_LIKELY" | "SIGNAL_WEAK" | "OK" | "INCONCLUSIVE";
  confidence: number;
  summary: string;
  evidence: Evidence[];
  suggestions: string[];
  rssiSamples: number[];
  meanRssi: number;
  stdRssi: number;
  currentNet: NetInfo | null;
  interferenceNetworks: NetInfo[];
  gatewayPing: PingResult | null;
  dnsPing: PingResult | null;
  internetPing: PingResult | null;
  ipInfo: IpInfo | null;
}

interface FixAction {
  id: string;
  title: string;
  detail: string;
  canAuto: boolean;
}

interface FixResult {
  actionId: string;
  success: boolean;
  message: string;
  openedSettings?: boolean;
}

interface ScenarioPreset {
  id: string;
  label: string;
  description: string;
  rssiSamples: number[];
  currentNet: NetInfo | null;
  scanResults: NetInfo[];
  ipInfo: IpInfo | null;
  gatewayPing: PingResult | null;
  dnsPing: PingResult | null;
  internetPing: PingResult | null;
}

const SCENARIOS: ScenarioPreset[] = [
  {
    id: "ok",
    label: "Healthy 5GHz",
    description: "Strong -52 dBm signal, low variance, 0% ping loss",
    rssiSamples: [-51, -52, -53, -52, -50, -52, -51, -53, -52, -51, -52, -53, -51, -52, -52, -51, -53, -52, -51, -52],
    currentNet: {
      ssid: "ZelHome_5G",
      bssid: "a4:2b:8c:10:44:91",
      rssi: -52,
      freqMhz: 5180,
      channel: 36,
      linkSpeedMbps: 433,
      capabilities: "[WPA2-PSK-CCMP][ESS]",
    },
    scanResults: [
      { ssid: "ZelHome_24G", bssid: "a4:2b:8c:10:44:90", rssi: -46, freqMhz: 2437, channel: 6, linkSpeedMbps: 0, capabilities: "[WPA2-PSK-CCMP]" },
      { ssid: "NeighborNet", bssid: "c8:3a:35:01:22:19", rssi: -74, freqMhz: 5745, channel: 149, linkSpeedMbps: 0, capabilities: "[WPA2-PSK-CCMP]" },
    ],
    ipInfo: { ip: "192.168.1.42", gateway: "192.168.1.1", dns1: "1.1.1.1", dns2: "8.8.8.8" },
    gatewayPing: { host: "192.168.1.1", sent: 4, received: 4, avgMs: 3.2, lossPct: 0 },
    dnsPing: { host: "8.8.8.8", sent: 4, received: 4, avgMs: 14.8, lossPct: 0 },
    internetPing: { host: "google.com", sent: 4, received: 4, avgMs: 18.4, lossPct: 0 },
  },
  {
    id: "hw_dead",
    label: "Hardware: Weak/Dead Radio",
    description: "Mean -86 dBm even near router — coax/module fault",
    rssiSamples: [-85, -87, -86, -88, -84, -86, -87, -85, -86, -88, -85, -86, -87, -86, -85, -86, -88, -87, -85, -86],
    currentNet: {
      ssid: "LivingRoom_5G",
      bssid: "1c:3b:f3:77:09:12",
      rssi: -86,
      freqMhz: 5220,
      channel: 44,
      linkSpeedMbps: 24,
      capabilities: "[WPA2-PSK-CCMP]",
    },
    scanResults: [],
    ipInfo: { ip: "192.168.1.88", gateway: "192.168.1.1", dns1: "192.168.1.1", dns2: "" },
    gatewayPing: { host: "192.168.1.1", sent: 4, received: 1, avgMs: 182.0, lossPct: 75 },
    dnsPing: { host: "8.8.8.8", sent: 4, received: 0, avgMs: 0, lossPct: 100 },
    internetPing: { host: "google.com", sent: 4, received: 0, avgMs: 0, lossPct: 100 },
  },
  {
    id: "hw_variance",
    label: "Hardware: Unstable RSSI",
    description: "Wild RSSI swings (-48 to -92 dBm, std > 15 dB)",
    rssiSamples: [-50, -88, -54, -91, -49, -86, -52, -90, -55, -87, -48, -92, -53, -89, -51, -85, -50, -90, -52, -88],
    currentNet: {
      ssid: "StudioTV_WiFi",
      bssid: "d4:6e:0e:41:88:02",
      rssi: -70,
      freqMhz: 2437,
      channel: 6,
      linkSpeedMbps: 72,
      capabilities: "[WPA2-PSK-CCMP]",
    },
    scanResults: [],
    ipInfo: { ip: "192.168.0.105", gateway: "192.168.0.1", dns1: "192.168.0.1", dns2: "" },
    gatewayPing: { host: "192.168.0.1", sent: 4, received: 3, avgMs: 38.5, lossPct: 25 },
    dnsPing: { host: "8.8.8.8", sent: 4, received: 3, avgMs: 54.0, lossPct: 25 },
    internetPing: { host: "google.com", sent: 4, received: 2, avgMs: 62.1, lossPct: 50 },
  },
  {
    id: "sw_dhcp",
    label: "Software: DHCP 169.254",
    description: "Link-local IP assigned — DHCP handshake failed",
    rssiSamples: [-58, -59, -58, -57, -58, -59, -58, -58, -57, -59, -58, -58, -59, -57, -58, -58, -59, -58, -57, -58],
    currentNet: {
      ssid: "HomeRouter",
      bssid: "b0:be:76:19:50:11",
      rssi: -58,
      freqMhz: 2412,
      channel: 1,
      linkSpeedMbps: 144,
      capabilities: "[WPA2-PSK-CCMP]",
    },
    scanResults: [],
    ipInfo: { ip: "169.254.44.19", gateway: "", dns1: "", dns2: "" },
    gatewayPing: null,
    dnsPing: { host: "8.8.8.8", sent: 4, received: 0, avgMs: 0, lossPct: 100 },
    internetPing: { host: "google.com", sent: 4, received: 0, avgMs: 0, lossPct: 100 },
  },
  {
    id: "sw_dns",
    label: "Software: DNS Blocked",
    description: "Gateway responds, 8.8.8.8 / internet unreachable",
    rssiSamples: [-55, -56, -55, -55, -54, -56, -55, -55, -56, -54, -55, -55, -56, -55, -54, -55, -56, -55, -55, -56],
    currentNet: {
      ssid: "FiberBox_5G",
      bssid: "e0:28:6d:90:12:40",
      rssi: -55,
      freqMhz: 5180,
      channel: 36,
      linkSpeedMbps: 390,
      capabilities: "[WPA2-PSK-CCMP]",
    },
    scanResults: [],
    ipInfo: { ip: "192.168.1.23", gateway: "192.168.1.1", dns1: "192.168.1.1", dns2: "" },
    gatewayPing: { host: "192.168.1.1", sent: 4, received: 4, avgMs: 2.9, lossPct: 0 },
    dnsPing: { host: "8.8.8.8", sent: 4, received: 0, avgMs: 0, lossPct: 100 },
    internetPing: { host: "google.com", sent: 4, received: 0, avgMs: 0, lossPct: 100 },
  },
  {
    id: "sw_congestion",
    label: "Software: Channel Congestion",
    description: "4 co-channel APs competing on Channel 6",
    rssiSamples: [-61, -62, -60, -61, -63, -61, -60, -62, -61, -61, -62, -60, -61, -62, -61, -60, -62, -61, -61, -62],
    currentNet: {
      ssid: "Apt4B_24G",
      bssid: "00:1a:2b:3c:4d:5e",
      rssi: -61,
      freqMhz: 2437,
      channel: 6,
      linkSpeedMbps: 72,
      capabilities: "[WPA2-PSK-CCMP]",
    },
    scanResults: [
      { ssid: "Apt4A_WiFi", bssid: "11:22:33:44:55:01", rssi: -58, freqMhz: 2437, channel: 6, linkSpeedMbps: 0, capabilities: "" },
      { ssid: "Apt3B_Guest", bssid: "11:22:33:44:55:02", rssi: -64, freqMhz: 2437, channel: 6, linkSpeedMbps: 0, capabilities: "" },
      { ssid: "Xfinity_Free", bssid: "11:22:33:44:55:03", rssi: -69, freqMhz: 2437, channel: 6, linkSpeedMbps: 0, capabilities: "" },
      { ssid: "SmartHome_Hub", bssid: "11:22:33:44:55:04", rssi: -71, freqMhz: 2437, channel: 6, linkSpeedMbps: 0, capabilities: "" },
    ],
    ipInfo: { ip: "10.0.0.18", gateway: "10.0.0.1", dns1: "10.0.0.1", dns2: "8.8.8.8" },
    gatewayPing: { host: "10.0.0.1", sent: 4, received: 4, avgMs: 24.0, lossPct: 0 },
    dnsPing: { host: "8.8.8.8", sent: 4, received: 4, avgMs: 42.0, lossPct: 0 },
    internetPing: { host: "google.com", sent: 4, received: 4, avgMs: 49.0, lossPct: 0 },
  },
  {
    id: "weak_signal",
    label: "Weak Signal (-74 dBm)",
    description: "Distance / walls attenuation on 2.4GHz",
    rssiSamples: [-73, -75, -74, -74, -73, -75, -74, -73, -75, -74, -74, -73, -75, -74, -73, -74, -75, -74, -73, -74],
    currentNet: {
      ssid: "BasementTV_24G",
      bssid: "38:d5:47:aa:bb:cc",
      rssi: -74,
      freqMhz: 2462,
      channel: 11,
      linkSpeedMbps: 54,
      capabilities: "[WPA2-PSK-CCMP]",
    },
    scanResults: [],
    ipInfo: { ip: "192.168.1.91", gateway: "192.168.1.1", dns1: "192.168.1.1", dns2: "" },
    gatewayPing: { host: "192.168.1.1", sent: 4, received: 4, avgMs: 11.4, lossPct: 0 },
    dnsPing: { host: "8.8.8.8", sent: 4, received: 4, avgMs: 23.1, lossPct: 0 },
    internetPing: { host: "google.com", sent: 4, received: 4, avgMs: 27.6, lossPct: 0 },
  },
];

function diagnosePreset(preset: ScenarioPreset): DiagnosticReport {
  const { rssiSamples, currentNet, scanResults, gatewayPing, dnsPing, internetPing, ipInfo } = preset;
  const mean = rssiSamples.length === 0 ? 0 : rssiSamples.reduce((a, b) => a + b, 0) / rssiSamples.length;
  const std =
    rssiSamples.length <= 1
      ? 0
      : Math.sqrt(rssiSamples.reduce((acc, s) => acc + (s - mean) * (s - mean), 0) / rssiSamples.length);
  const min = rssiSamples.length === 0 ? 0 : Math.min(...rssiSamples);
  const max = rssiSamples.length === 0 ? 0 : Math.max(...rssiSamples);
  const interferenceNetworks =
    currentNet == null ? [] : scanResults.filter((n) => n.channel === currentNet.channel && n.ssid !== currentNet.ssid);

  const evidence: Evidence[] = [];
  let verdict: DiagnosticReport["verdict"];
  let confidence: number;
  let summary: string;
  let suggestions: string[];

  if (rssiSamples.length >= 5 && mean < -80 && max < -70) {
    verdict = "HARDWARE_LIKELY";
    confidence = 90;
    summary = "Signal not reaching the radio even at close range — antenna/module fault likely.";
    evidence.push({ title: "RSSI mean", detail: `${mean.toFixed(1)} dBm`, severity: "ERROR" });
    evidence.push({ title: "RSSI max", detail: `${max} dBm`, severity: "ERROR" });
    suggestions = [
      "Plug a USB WiFi dongle (RTL8811AU/8812BU recommended).",
      "Or use Ethernet if the TV has a port.",
      "If confident, open TV and reseat antenna coax.",
    ];
  } else if (rssiSamples.length >= 5 && std > 15) {
    verdict = "HARDWARE_LIKELY";
    confidence = 80;
    summary = "RSSI unstable (large variance) — intermittent antenna or failing radio.";
    evidence.push({ title: "RSSI std dev", detail: `${std.toFixed(1)} dB`, severity: "ERROR" });
    evidence.push({ title: "RSSI range", detail: `${min} to ${max}`, severity: "WARN" });
    suggestions = [
      "Likely hardware. USB WiFi dongle is the fastest fix.",
      "Try a different band (2.4GHz if currently 5GHz).",
    ];
  } else if (currentNet && currentNet.linkSpeedMbps >= 1 && currentNet.linkSpeedMbps <= 12 && mean > -65) {
    verdict = "HARDWARE_LIKELY";
    confidence = 75;
    summary = "Strong signal but very low link speed — radio/firmware issue.";
    evidence.push({ title: "Link speed", detail: `${currentNet.linkSpeedMbps} Mbps`, severity: "ERROR" });
    evidence.push({ title: "RSSI mean", detail: `${mean.toFixed(1)} dBm`, severity: "INFO" });
    suggestions = ["Try a USB WiFi dongle.", "Update TV firmware if available."];
  } else if (ipInfo && ipInfo.ip.startsWith("169.254")) {
    verdict = "SOFTWARE_LIKELY";
    confidence = 85;
    summary = "DHCP failed — TV got a 169.254.x.x link-local IP.";
    evidence.push({ title: "IP", detail: ipInfo.ip, severity: "ERROR" });
    suggestions = [
      "Reboot router and TV.",
      "Try 'Forget network' then reconnect.",
      "Check DHCP pool on router.",
    ];
  } else if (gatewayPing && gatewayPing.lossPct >= 50) {
    verdict = "SOFTWARE_LIKELY";
    confidence = 70;
    summary = "Gateway unreachable — link/association issue.";
    evidence.push({
      title: "Gateway ping",
      detail: `${gatewayPing.received}/${gatewayPing.sent}, ${gatewayPing.lossPct}% loss`,
      severity: "ERROR",
    });
    suggestions = [
      "Reconnect to WiFi.",
      "Move closer to router.",
      "Check router channel (1/6/11 for 2.4GHz).",
    ];
  } else if (gatewayPing && gatewayPing.received > 0 && dnsPing && dnsPing.lossPct >= 50) {
    verdict = "SOFTWARE_LIKELY";
    confidence = 85;
    summary = "DNS resolution failing — gateway works but 8.8.8.8 unreachable.";
    evidence.push({ title: "DNS ping", detail: `${dnsPing.received}/${dnsPing.sent}`, severity: "ERROR" });
    suggestions = [
      "Set static DNS 1.1.1.1 in TV WiFi settings.",
      "Or use Fix button to attempt DNS change.",
    ];
  } else if (interferenceNetworks.length >= 3) {
    verdict = "SOFTWARE_LIKELY";
    confidence = 65;
    summary = `Channel ${currentNet?.channel} is congested (${interferenceNetworks.length} other networks).`;
    evidence.push({
      title: "Channel",
      detail: `${currentNet?.channel} (${interferenceNetworks.length} co-channel APs)`,
      severity: "WARN",
    });
    suggestions = [
      "Change router to a less crowded channel.",
      "Prefer 2.4GHz channels 1, 6, or 11.",
      "Or move TV closer to router.",
    ];
  } else if (currentNet && currentNet.freqMhz >= 5000 && mean < -75) {
    verdict = "SOFTWARE_LIKELY";
    confidence = 60;
    summary = "Weak 5GHz signal — 5GHz chain may be degraded.";
    evidence.push({ title: "Band", detail: `5GHz, RSSI ${mean.toFixed(1)} dBm`, severity: "WARN" });
    suggestions = [
      "Force 2.4GHz on the TV band.",
      "Or split SSID into 2.4G / 5G and connect TV to 2.4G.",
    ];
  } else if (rssiSamples.length >= 5 && mean >= -65) {
    verdict = "OK";
    confidence = 90;
    summary = "WiFi health looks good.";
    suggestions = ["No action needed."];
  } else if (rssiSamples.length >= 5 && mean >= -80 && mean <= -65) {
    verdict = "SIGNAL_WEAK";
    confidence = 70;
    summary = "Signal weak but not hardware-dead — likely distance/walls.";
    suggestions = ["Move router closer or add mesh node.", "Prefer 2.4GHz for range."];
  } else {
    verdict = "INCONCLUSIVE";
    confidence = 30;
    summary = "Not enough data collected. Try again on a live WiFi connection.";
    suggestions = ["Ensure WiFi is enabled and connected, then run diagnostic again."];
  }

  if (currentNet) {
    evidence.push({ title: "SSID", detail: currentNet.ssid, severity: "INFO" });
    evidence.push({ title: "Band", detail: currentNet.freqMhz >= 5000 ? "5GHz" : "2.4GHz", severity: "INFO" });
    evidence.push({ title: "Link speed", detail: `${currentNet.linkSpeedMbps} Mbps`, severity: "INFO" });
  }

  return {
    verdict,
    confidence,
    summary,
    evidence,
    suggestions,
    rssiSamples,
    meanRssi: mean,
    stdRssi: std,
    currentNet,
    interferenceNetworks,
    gatewayPing,
    dnsPing,
    internetPing,
    ipInfo,
  };
}

function suggestFixesFor(report: DiagnosticReport): FixAction[] {
  switch (report.verdict) {
    case "HARDWARE_LIKELY":
      return [
        {
          id: "buy_dongle",
          title: "Buy USB dongle (manual)",
          detail: "Use a supported USB WiFi dongle (RTL8811AU/8812BU) or plug in Ethernet.",
          canAuto: false,
        },
        {
          id: "open_settings",
          title: "Open WiFi settings",
          detail: "Open system WiFi settings.",
          canAuto: false,
        },
      ];
    case "SOFTWARE_LIKELY": {
      const isDhcp = report.ipInfo?.ip.startsWith("169.254");
      const isDns =
        report.gatewayPing != null &&
        report.gatewayPing.received > 0 &&
        report.dnsPing != null &&
        report.dnsPing.lossPct >= 50;
      const isCongestion = report.interferenceNetworks.length >= 3;
      if (isDhcp) {
        return [
          { id: "toggle_wifi", title: "Toggle WiFi off/on", detail: "Reset the WiFi interface to renew DHCP lease.", canAuto: true },
          { id: "forget_reconnect", title: "Forget & reconnect", detail: "Remove saved WiFi profile and open settings to reconnect.", canAuto: true },
          { id: "open_settings", title: "Open WiFi settings", detail: "Open system WiFi settings.", canAuto: false },
        ];
      }
      if (isDns) {
        return [
          { id: "set_dns", title: "Set static DNS 1.1.1.1", detail: "Attempt to configure Cloudflare 1.1.1.1 / Google 8.8.8.8 DNS.", canAuto: true },
          { id: "open_settings", title: "Open WiFi settings", detail: "Open system WiFi settings to configure static IP/DNS.", canAuto: false },
        ];
      }
      if (isCongestion) {
        return [
          { id: "switch_24ghz", title: "Switch to 2.4GHz twin network", detail: "Look for a 2.4GHz SSID with the same prefix.", canAuto: true },
          { id: "open_settings", title: "Open WiFi settings (change AP side)", detail: "Open system WiFi settings or adjust router channel.", canAuto: false },
        ];
      }
      return [
        { id: "toggle_wifi", title: "Toggle WiFi off/on", detail: "Reset the WiFi interface and re-associate.", canAuto: true },
        { id: "switch_24ghz", title: "Try 2.4GHz if on 5GHz", detail: "Check nearby 2.4GHz networks for stronger range.", canAuto: true },
        { id: "open_settings", title: "Open WiFi settings", detail: "Open system WiFi settings.", canAuto: false },
      ];
    }
    case "SIGNAL_WEAK":
      return [
        { id: "switch_24ghz", title: "Try 2.4GHz if on 5GHz", detail: "2.4GHz travels farther through walls than 5GHz.", canAuto: true },
        { id: "open_settings", title: "Open WiFi settings", detail: "Open system WiFi settings.", canAuto: false },
      ];
    case "OK":
      return [
        { id: "no_fix", title: "No fix needed", detail: "WiFi connection looks healthy.", canAuto: false },
        { id: "open_settings", title: "Open WiFi settings", detail: "Open system WiFi settings.", canAuto: false },
      ];
    default:
      return [
        { id: "rerun_info", title: "Run diagnostic again", detail: "Go back and run diagnostic on a live WiFi connection.", canAuto: false },
        { id: "open_settings", title: "Open WiFi settings", detail: "Open system WiFi settings.", canAuto: false },
      ];
  }
}

export function App() {
  const projectFiles: ProjectFile[] = useMemo(() => {
    return Object.entries(rawProjectFiles)
      .map(([rawPath, content]) => ({
        path: rawPath.replace(/^\.\.\//, ""),
        content,
      }))
      .sort((a, b) => a.path.localeCompare(b.path));
  }, []);

  const [mode, setMode] = useState<"simulator" | "files">("simulator");
  const [tab, setTab] = useState<0 | 1 | 2>(0);
  const [scenarioId, setScenarioId] = useState<string>("ok");
  const [isScanning, setIsScanning] = useState(false);
  const [scanProgress, setScanProgress] = useState(0);
  const [report, setReport] = useState<DiagnosticReport | null>(null);
  const [fixes, setFixes] = useState<FixAction[]>([]);
  const [fixRunning, setFixRunning] = useState<string | null>(null);
  const [fixResults, setFixResults] = useState<FixResult[]>([]);
  const [logs, setLogs] = useState<string[]>([]);

  const [selectedFile, setSelectedFile] = useState<string>(
    "app/src/main/java/com/zelwifi/doctor/data/DiagnosisEngine.kt"
  );
  const [fileFilter, setFileFilter] = useState("");
  const [copiedMsg, setCopiedMsg] = useState<string | null>(null);

  const tvContainerRef = useRef<HTMLDivElement>(null);

  const activeScenario = useMemo(
    () => SCENARIOS.find((s) => s.id === scenarioId) ?? SCENARIOS[0],
    [scenarioId]
  );

  const appendLog = (msg: string) => {
    const now = new Date();
    const hh = String(now.getHours()).padStart(2, "0");
    const mm = String(now.getMinutes()).padStart(2, "0");
    const ss = String(now.getSeconds()).padStart(2, "0");
    setLogs((prev) => [`[${hh}:${mm}:${ss}] ${msg}`, ...prev].slice(0, 200));
  };

  const runDiagnostic = () => {
    if (isScanning) return;
    setIsScanning(true);
    setScanProgress(0);
    setFixResults([]);
    appendLog("Starting diagnostic…");
    appendLog("Sampling RSSI (20x)…");

    let step = 0;
    const timer = window.setInterval(() => {
      step += 1;
      setScanProgress(step);
      if (step === 6) {
        appendLog(`Current SSID: ${activeScenario.currentNet?.ssid ?? "none"}`);
      } else if (step === 11) {
        appendLog(`Nearby APs found: ${activeScenario.scanResults.length}`);
        appendLog(`IP: ${activeScenario.ipInfo?.ip ?? "none"} GW: ${activeScenario.ipInfo?.gateway || "none"}`);
      } else if (step === 15) {
        if (activeScenario.ipInfo?.gateway) {
          appendLog(`Pinging gateway ${activeScenario.ipInfo.gateway}…`);
        }
        appendLog("Pinging DNS 8.8.8.8…");
      } else if (step === 18) {
        appendLog("Pinging internet google.com…");
      } else if (step >= 20) {
        window.clearInterval(timer);
        const rep = diagnosePreset(activeScenario);
        setReport(rep);
        setFixes(suggestFixesFor(rep));
        appendLog(`Verdict: ${rep.verdict} (${rep.confidence}%)`);
        setIsScanning(false);
        setTab(1);
      }
    }, 110);
  };

  const runFix = (action: FixAction) => {
    if (fixRunning) return;
    setFixRunning(action.id);
    appendLog(`Running fix: ${action.title}`);

    window.setTimeout(() => {
      let res: FixResult;
      if (action.id === "toggle_wifi") {
        res = { actionId: action.id, success: true, message: "WiFi toggled (simulated on Android TV)" };
      } else if (action.id === "set_dns") {
        res = {
          actionId: action.id,
          success: false,
          message: "Android blocked DNS change — open WiFi settings and set static DNS manually",
          openedSettings: true,
        };
      } else if (action.id === "forget_reconnect") {
        res = {
          actionId: action.id,
          success: false,
          message: "Password required — open WiFi settings to re-add",
          openedSettings: true,
        };
      } else if (action.id === "switch_24ghz") {
        res = {
          actionId: action.id,
          success: true,
          message: "Opened WiFi settings to connect to 2.4GHz twin SSID",
          openedSettings: true,
        };
      } else if (action.id === "open_settings") {
        res = { actionId: action.id, success: true, message: "Opened WiFi settings", openedSettings: true };
      } else if (action.id === "no_fix") {
        res = { actionId: action.id, success: true, message: "No fix needed" };
      } else {
        res = { actionId: action.id, success: false, message: action.detail };
      }
      setFixResults((prev) => [...prev, res]);
      appendLog(res.success ? `Fix OK: ${res.message}` : `Fix failed: ${res.message}`);
      setFixRunning(null);
    }, 650);
  };

  // D-Pad keyboard navigation inside simulator
  useEffect(() => {
    if (mode !== "simulator") return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (!["ArrowDown", "ArrowUp", "ArrowLeft", "ArrowRight"].includes(e.key)) return;
      const container = tvContainerRef.current;
      if (!container) return;
      const focusables = Array.from(
        container.querySelectorAll<HTMLElement>("[data-dpad='true']:not([disabled])")
      );
      if (focusables.length === 0) return;
      const active = document.activeElement as HTMLElement | null;
      const idx = active ? focusables.indexOf(active) : -1;
      e.preventDefault();
      if (e.key === "ArrowDown" || e.key === "ArrowRight") {
        const next = focusables[(idx + 1) % focusables.length];
        next?.focus();
      } else {
        const prev = focusables[(idx - 1 + focusables.length) % focusables.length];
        prev?.focus();
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [mode, tab, report, fixes]);

  const verdictColor = (verdict: string) => {
    switch (verdict) {
      case "OK":
        return "#00E5A0";
      case "HARDWARE_LIKELY":
        return "#FF5252";
      case "SOFTWARE_LIKELY":
      case "SIGNAL_WEAK":
        return "#FFC107";
      default:
        return "rgba(232, 236, 244, 0.6)";
    }
  };

  const filteredFiles = useMemo(() => {
    const q = fileFilter.trim().toLowerCase();
    if (!q) return projectFiles;
    return projectFiles.filter((f) => f.path.toLowerCase().includes(q));
  }, [projectFiles, fileFilter]);

  const currentFile = useMemo(
    () => projectFiles.find((f) => f.path === selectedFile) ?? projectFiles[0],
    [projectFiles, selectedFile]
  );

  const copyText = async (text: string, label: string) => {
    try {
      await navigator.clipboard.writeText(text);
      setCopiedMsg(label);
      window.setTimeout(() => setCopiedMsg(null), 2000);
    } catch {
      setCopiedMsg("Copy failed");
    }
  };

  return (
    <div className="min-h-screen bg-[#0A0E1A] text-[#E8ECF4] flex flex-col">
      {/* Top Studio Header */}
      <header className="border-b border-white/10 bg-[#0D1324]/90 backdrop-blur px-6 py-4 flex flex-wrap items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 rounded-xl bg-[#121826] border border-[#00E5A0]/40 flex items-center justify-center">
            <svg viewBox="0 0 108 108" className="w-7 h-7">
              <path d="M24,46C40,30 68,30 84,46" fill="none" stroke="#00E5A0" strokeWidth="8" strokeLinecap="round" />
              <path d="M34,58C45,47 63,47 74,58" fill="none" stroke="#7C4DFF" strokeWidth="8" strokeLinecap="round" />
              <circle cx="54" cy="70" r="7" fill="#00E5A0" />
            </svg>
          </div>
          <div>
            <h1 className="text-lg font-bold tracking-tight text-[#00E5A0]">Zel WiFi Doctor</h1>
            <p className="text-xs text-[#E8ECF4]/65">
              Native Android TV Kotlin + Jetpack Compose Project ({projectFiles.length} files)
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2">
          <button
            onClick={() => setMode("simulator")}
            className={`px-4 py-2 rounded-xl text-xs font-semibold tracking-wider uppercase transition border ${
              mode === "simulator"
                ? "bg-[#00E5A0]/15 text-[#00E5A0] border-[#00E5A0]"
                : "bg-[#121826] text-[#E8ECF4]/70 border-white/10 hover:border-white/30"
            }`}
          >
            Android TV Simulator
          </button>
          <button
            onClick={() => setMode("files")}
            className={`px-4 py-2 rounded-xl text-xs font-semibold tracking-wider uppercase transition border ${
              mode === "files"
                ? "bg-[#7C4DFF]/20 text-[#E8ECF4] border-[#7C4DFF]"
                : "bg-[#121826] text-[#E8ECF4]/70 border-white/10 hover:border-white/30"
            }`}
          >
            Project Files ({projectFiles.length})
          </button>
        </div>
      </header>

      {mode === "simulator" ? (
        <main className="flex-1 max-w-6xl w-full mx-auto px-6 py-6 flex flex-col gap-5">
          {/* Scenario Selector */}
          <div className="bg-[#121826] border border-white/10 rounded-2xl p-4 flex flex-col gap-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="text-[11px] font-semibold uppercase tracking-[1.5px] text-[#E8ECF4]/70">
                Simulated WiFi Condition (DiagnosisEngine Test Vector)
              </span>
              <span className="text-xs text-[#FFD700]">
                Tip: Use Arrow Keys + Enter to test D-Pad focus rings
              </span>
            </div>
            <div className="flex flex-wrap gap-2">
              {SCENARIOS.map((sc) => (
                <button
                  key={sc.id}
                  onClick={() => setScenarioId(sc.id)}
                  className={`px-3 py-1.5 rounded-lg text-xs font-medium transition border ${
                    scenarioId === sc.id
                      ? "bg-[#00E5A0]/15 text-[#00E5A0] border-[#00E5A0]"
                      : "bg-[#0A0E1A] text-[#E8ECF4]/70 border-white/10 hover:border-white/25"
                  }`}
                >
                  {sc.label}
                </button>
              ))}
            </div>
            <p className="text-xs text-[#E8ECF4]/60">{activeScenario.description}</p>
          </div>

          {/* Android TV 16:9 Bezel */}
          <div
            ref={tvContainerRef}
            className="bg-[#0A0E1A] border-2 border-white/15 rounded-3xl shadow-2xl overflow-hidden flex flex-col min-h-[540px]"
          >
            {/* Top Bar Step Indicator */}
            <div className="px-6 py-3 border-b border-white/10 flex items-center justify-between bg-[#0E1424]">
              <div className="flex items-center gap-5 text-xs">
                <button
                  onClick={() => setTab(0)}
                  className={tab === 0 ? "font-bold text-[#00E5A0]" : "text-[#E8ECF4]/45 hover:text-[#E8ECF4]/80"}
                >
                  ① Diagnostic
                </button>
                <button
                  onClick={() => setTab(1)}
                  className={tab === 1 ? "font-bold text-[#00E5A0]" : "text-[#E8ECF4]/45 hover:text-[#E8ECF4]/80"}
                >
                  ② Results
                </button>
                <button
                  onClick={() => setTab(2)}
                  className={tab === 2 ? "font-bold text-[#00E5A0]" : "text-[#E8ECF4]/45 hover:text-[#E8ECF4]/80"}
                >
                  ③ Fix
                </button>
              </div>
              <span className="text-[11px] font-mono text-[#E8ECF4]/45">com.zelwifi.doctor • API 34 Leanback</span>
            </div>

            {/* Screen Body */}
            <div className="flex-1 p-6 flex flex-col">
              {tab === 0 && (
                <div className="flex-1 flex flex-col">
                  <h2 className="text-2xl font-bold text-[#00E5A0]">Zel WiFi Doctor</h2>
                  <p className="text-xs text-[#E8ECF4]/70 mt-0.5">Diagnostic + Fix</p>
                  <p className="text-sm text-[#E8ECF4]/90 mt-4 max-w-2xl">
                    This will sample WiFi signal 20 times over ~8 seconds, scan nearby networks, and ping gateway / DNS / internet.
                  </p>

                  <div className="flex flex-wrap items-center gap-4 mt-5">
                    <button
                      data-dpad="true"
                      disabled={isScanning}
                      onClick={runDiagnostic}
                      className="px-6 py-3.5 rounded-xl text-sm font-bold tracking-wider border border-[#00E5A0]/65 bg-[#00E5A0]/15 text-[#00E5A0] transition focus:outline-none focus:ring-0 focus:border-[3px] focus:border-[#FFD700] focus:bg-[#1A2340] focus:text-[#FFD700] focus:scale-[1.03] disabled:opacity-40"
                    >
                      START DIAGNOSTIC
                    </button>

                    {report && !isScanning && (
                      <button
                        data-dpad="true"
                        onClick={() => setTab(1)}
                        className="px-6 py-3.5 rounded-xl text-sm font-bold tracking-wider border border-[#7C4DFF]/65 bg-[#7C4DFF]/15 text-[#7C4DFF] transition focus:outline-none focus:border-[3px] focus:border-[#FFD700] focus:bg-[#1A2340] focus:text-[#FFD700] focus:scale-[1.03]"
                      >
                        VIEW RESULTS →
                      </button>
                    )}
                  </div>

                  {isScanning && (
                    <div className="flex items-center gap-3 mt-4 text-sm text-[#00E5A0]">
                      <div className="w-5 h-5 rounded-full border-2 border-[#00E5A0] border-t-transparent animate-spin" />
                      <span>Sampling signal… ({scanProgress}/20)</span>
                    </div>
                  )}

                  <div className="mt-6 flex-1 flex flex-col">
                    <span className="text-[11px] font-semibold uppercase tracking-[1.5px] text-[#E8ECF4]/70 mb-2">
                      LIVE LOG
                    </span>
                    <div className="flex-1 bg-[#121826] border border-[#00E5A0]/25 rounded-2xl p-4 font-mono text-xs space-y-1">
                      {logs.length === 0 ? (
                        <p className="text-[#E8ECF4]/50">Ready. Press START DIAGNOSTIC with D-pad or click.</p>
                      ) : (
                        logs.slice(0, 8).map((line, i) => (
                          <p key={i} className="text-[#E8ECF4]/85">
                            {line}
                          </p>
                        ))
                      )}
                    </div>
                  </div>
                </div>
              )}

              {tab === 1 && (
                <div className="flex-1 flex flex-col gap-4">
                  {!report ? (
                    <div className="space-y-4">
                      <div
                        data-dpad="true"
                        tabIndex={0}
                        onClick={() => setTab(0)}
                        className="bg-[#121826] border border-[#FFC107]/40 rounded-2xl p-4 cursor-pointer focus:outline-none focus:border-[3px] focus:border-[#FFD700] focus:bg-[#1A2340]"
                      >
                        <p className="font-semibold">No report yet — run diagnostic first</p>
                      </div>
                      <button
                        data-dpad="true"
                        onClick={() => setTab(0)}
                        className="px-6 py-3 rounded-xl text-sm font-bold border border-[#00E5A0]/65 bg-[#00E5A0]/15 text-[#00E5A0] focus:outline-none focus:border-[3px] focus:border-[#FFD700] focus:text-[#FFD700]"
                      >
                        BACK
                      </button>
                    </div>
                  ) : (
                    <>
                      {/* Verdict Card */}
                      <div
                        className="bg-[#121826] rounded-2xl p-4 border"
                        style={{ borderColor: verdictColor(report.verdict) }}
                      >
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <h2 className="text-2xl font-bold" style={{ color: verdictColor(report.verdict) }}>
                            {report.verdict.replace(/_/g, " ")}
                          </h2>
                          <span
                            className="px-3 py-1 rounded-full text-xs font-bold border"
                            style={{
                              color: verdictColor(report.verdict),
                              borderColor: verdictColor(report.verdict),
                              backgroundColor: "rgba(255,255,255,0.04)",
                            }}
                          >
                            {report.verdict.replace(/_/g, " ")} • {report.confidence}%
                          </span>
                        </div>
                        <p className="text-xs text-[#E8ECF4]/65 mt-1">{report.confidence}% confidence</p>
                        <p className="text-sm text-[#E8ECF4] mt-1.5">{report.summary}</p>
                      </div>

                      <div className="grid grid-cols-1 md:grid-cols-2 gap-4 flex-1">
                        {/* Evidence */}
                        <div className="flex flex-col">
                          <span className="text-[11px] font-semibold uppercase tracking-[1.5px] text-[#E8ECF4]/70 mb-1.5">
                            EVIDENCE
                          </span>
                          <div className="flex-1 bg-[#121826] border border-[#00E5A0]/25 rounded-xl p-3 space-y-2 max-h-56 overflow-y-auto">
                            {report.evidence.map((ev, idx) => (
                              <div key={idx}>
                                <p
                                  className="text-[13px] font-semibold"
                                  style={{
                                    color:
                                      ev.severity === "ERROR"
                                        ? "#FF5252"
                                        : ev.severity === "WARN"
                                        ? "#FFC107"
                                        : "#00E5A0",
                                  }}
                                >
                                  {ev.title}
                                </p>
                                <p className="text-xs text-[#E8ECF4]/70">{ev.detail}</p>
                              </div>
                            ))}
                          </div>
                        </div>

                        {/* Suggestions + RSSI + Pings */}
                        <div className="flex flex-col gap-3">
                          <div>
                            <span className="text-[11px] font-semibold uppercase tracking-[1.5px] text-[#E8ECF4]/70">
                              SUGGESTIONS
                            </span>
                            <div className="mt-1.5 bg-[#121826] border border-[#7C4DFF]/35 rounded-xl p-3 space-y-1">
                              {report.suggestions.map((s, idx) => (
                                <p key={idx} className="text-xs text-[#E8ECF4]/90">
                                  • {s}
                                </p>
                              ))}
                            </div>
                          </div>

                          <div>
                            <span className="text-[11px] font-semibold uppercase tracking-[1.5px] text-[#E8ECF4]/70">
                              RSSI SAMPLES ({Math.round(report.meanRssi)} dBm avg, σ={report.stdRssi.toFixed(1)})
                            </span>
                            <div className="mt-1.5 h-12 bg-[#121826] border border-[#00E5A0]/25 rounded-xl px-2.5 py-1.5 flex items-end gap-1">
                              {report.rssiSamples.map((rssi, idx) => {
                                const norm = Math.min(70, Math.max(5, rssi + 100)) / 70;
                                const col = rssi >= -65 ? "#00E5A0" : rssi >= -80 ? "#FFC107" : "#FF5252";
                                return (
                                  <div
                                    key={idx}
                                    title={`${rssi} dBm`}
                                    className="flex-1 rounded-sm"
                                    style={{ height: `${Math.round(norm * 34)}px`, backgroundColor: col }}
                                  />
                                );
                              })}
                            </div>
                          </div>

                          <div>
                            <span className="text-[11px] font-semibold uppercase tracking-[1.5px] text-[#E8ECF4]/70">
                              PINGS
                            </span>
                            <div className="mt-1.5 grid grid-cols-3 gap-2">
                              {[
                                { label: "GW", ping: report.gatewayPing },
                                { label: "DNS", ping: report.dnsPing },
                                { label: "NET", ping: report.internetPing },
                              ].map(({ label, ping }) => {
                                const col = !ping
                                  ? "rgba(232,236,244,0.45)"
                                  : ping.lossPct === 0
                                  ? "#00E5A0"
                                  : ping.lossPct < 50
                                  ? "#FFC107"
                                  : "#FF5252";
                                return (
                                  <div
                                    key={label}
                                    className="bg-[#121826] rounded-lg p-2 border"
                                    style={{ borderColor: col }}
                                  >
                                    <p className="text-[11px] font-bold" style={{ color: col }}>
                                      {label}
                                    </p>
                                    <p className="text-[11px] text-[#E8ECF4]/80 truncate">
                                      {ping
                                        ? `${ping.host}: ${ping.received}/${ping.sent}, ${Math.round(ping.avgMs)}ms, ${Math.round(ping.lossPct)}%`
                                        : "n/a"}
                                    </p>
                                  </div>
                                );
                              })}
                            </div>
                          </div>
                        </div>
                      </div>

                      <div className="flex items-center gap-4 pt-1">
                        <button
                          data-dpad="true"
                          onClick={() => setTab(0)}
                          className="px-6 py-3 rounded-xl text-sm font-bold border border-[#00E5A0]/65 bg-[#00E5A0]/15 text-[#00E5A0] focus:outline-none focus:border-[3px] focus:border-[#FFD700] focus:bg-[#1A2340] focus:text-[#FFD700] focus:scale-[1.03]"
                        >
                          BACK
                        </button>
                        <button
                          data-dpad="true"
                          onClick={() => setTab(2)}
                          className="px-6 py-3 rounded-xl text-sm font-bold border border-[#7C4DFF]/65 bg-[#7C4DFF]/15 text-[#7C4DFF] focus:outline-none focus:border-[3px] focus:border-[#FFD700] focus:bg-[#1A2340] focus:text-[#FFD700] focus:scale-[1.03]"
                        >
                          FIX →
                        </button>
                      </div>
                    </>
                  )}
                </div>
              )}

              {tab === 2 && (
                <div className="flex-1 flex flex-col gap-4">
                  {!report ? (
                    <div className="space-y-4">
                      <p className="text-lg font-semibold text-[#FFC107]">Run diagnostic first</p>
                      <button
                        data-dpad="true"
                        onClick={() => setTab(1)}
                        className="px-6 py-3 rounded-xl text-sm font-bold border border-[#00E5A0]/65 bg-[#00E5A0]/15 text-[#00E5A0] focus:outline-none focus:border-[3px] focus:border-[#FFD700]"
                      >
                        BACK
                      </button>
                    </div>
                  ) : (
                    <>
                      <h2 className="text-2xl font-bold text-[#00E5A0]">
                        FIXES for {report.verdict.replace(/_/g, " ")}
                      </h2>
                      <div className="space-y-3 flex-1">
                        {fixes.map((action) => (
                          <button
                            key={action.id}
                            data-dpad="true"
                            onClick={() => runFix(action)}
                            className="w-full text-left bg-[#121826] rounded-2xl p-4 border transition focus:outline-none focus:border-[3px] focus:border-[#FFD700] focus:bg-[#1A2340] focus:scale-[1.01]"
                            style={{
                              borderColor: action.canAuto ? "rgba(0, 229, 160, 0.45)" : "rgba(255, 193, 7, 0.45)",
                            }}
                          >
                            <div className="flex items-center justify-between gap-2">
                              <span className="text-base font-semibold text-[#E8ECF4]">{action.title}</span>
                              {!action.canAuto && (
                                <span className="px-2 py-0.5 rounded-full text-[10px] font-bold text-[#FFD700] border border-[#FFD700]/70 bg-[#FFD700]/15">
                                  MANUAL
                                </span>
                              )}
                            </div>
                            <p className="text-xs text-[#E8ECF4]/70 mt-1">{action.detail}</p>
                            {fixRunning === action.id && (
                              <div className="flex items-center gap-2 mt-2 text-xs text-[#00E5A0]">
                                <div className="w-4 h-4 rounded-full border-2 border-[#00E5A0] border-t-transparent animate-spin" />
                                <span>Running…</span>
                              </div>
                            )}
                          </button>
                        ))}
                      </div>

                      {fixResults.length > 0 && (
                        <div>
                          <span className="text-[11px] font-semibold uppercase tracking-[1.5px] text-[#E8ECF4]/70">
                            FIX RESULTS
                          </span>
                          <div className="mt-1.5 bg-[#121826] border border-[#00E5A0]/25 rounded-xl p-3 space-y-1">
                            {fixResults.map((r, i) => (
                              <p key={i} className={`text-xs ${r.success ? "text-[#00E5A0]" : "text-[#FF5252]"}`}>
                                {r.success ? "✅" : "❌"} {r.actionId}: {r.message}
                              </p>
                            ))}
                          </div>
                        </div>
                      )}

                      <div>
                        <button
                          data-dpad="true"
                          onClick={() => setTab(1)}
                          className="px-6 py-3 rounded-xl text-sm font-bold border border-[#7C4DFF]/65 bg-[#7C4DFF]/15 text-[#7C4DFF] focus:outline-none focus:border-[3px] focus:border-[#FFD700] focus:bg-[#1A2340] focus:text-[#FFD700] focus:scale-[1.03]"
                        >
                          BACK TO RESULTS
                        </button>
                      </div>
                    </>
                  )}
                </div>
              )}
            </div>
          </div>
        </main>
      ) : (
        <main className="flex-1 max-w-7xl w-full mx-auto px-6 py-6 grid grid-cols-1 lg:grid-cols-12 gap-5">
          {/* File Tree Sidebar */}
          <aside className="lg:col-span-4 bg-[#121826] border border-white/10 rounded-2xl p-4 flex flex-col gap-3 max-h-[75vh]">
            <div className="flex items-center justify-between gap-2">
              <span className="text-[11px] font-semibold uppercase tracking-[1.5px] text-[#E8ECF4]/70">
                File Tree ({filteredFiles.length}/{projectFiles.length})
              </span>
              <button
                onClick={() =>
                  copyText(
                    projectFiles.map((f) => `// ===== FILE: ${f.path} =====\n${f.content}`).join("\n"),
                    "Copied all 20 files!"
                  )
                }
                className="px-2.5 py-1 rounded-lg text-[11px] font-semibold bg-[#7C4DFF]/20 border border-[#7C4DFF]/50 text-[#E8ECF4] hover:bg-[#7C4DFF]/35"
              >
                Copy All
              </button>
            </div>
            <input
              value={fileFilter}
              onChange={(e) => setFileFilter(e.target.value)}
              placeholder="Filter files..."
              className="w-full px-3 py-2 rounded-xl bg-[#0A0E1A] border border-white/10 text-xs text-[#E8ECF4] placeholder:text-[#E8ECF4]/40 focus:outline-none focus:border-[#00E5A0]"
            />
            <div className="flex-1 overflow-y-auto space-y-1 pr-1">
              {filteredFiles.map((f) => (
                <button
                  key={f.path}
                  onClick={() => setSelectedFile(f.path)}
                  className={`w-full text-left px-3 py-2 rounded-xl text-xs font-mono truncate transition border ${
                    currentFile?.path === f.path
                      ? "bg-[#00E5A0]/15 text-[#00E5A0] border-[#00E5A0]/60"
                      : "bg-transparent text-[#E8ECF4]/75 border-transparent hover:bg-white/5"
                  }`}
                  title={f.path}
                >
                  {f.path}
                </button>
              ))}
            </div>
          </aside>

          {/* Code Viewer */}
          <section className="lg:col-span-8 bg-[#121826] border border-white/10 rounded-2xl p-4 flex flex-col max-h-[75vh]">
            {currentFile && (
              <>
                <div className="flex items-center justify-between gap-2 pb-3 border-b border-white/10">
                  <span className="font-mono text-xs text-[#00E5A0] truncate">{currentFile.path}</span>
                  <div className="flex items-center gap-2">
                    {copiedMsg && <span className="text-xs text-[#FFD700]">{copiedMsg}</span>}
                    <button
                      onClick={() => copyText(currentFile.content, `Copied ${currentFile.path}`)}
                      className="px-3 py-1.5 rounded-lg text-xs font-semibold bg-[#00E5A0]/15 border border-[#00E5A0]/50 text-[#00E5A0] hover:bg-[#00E5A0]/25"
                    >
                      Copy File
                    </button>
                  </div>
                </div>
                <pre className="flex-1 overflow-auto mt-3 p-4 rounded-xl bg-[#0A0E1A] border border-white/5 text-xs font-mono text-[#E8ECF4]/90 leading-relaxed">
                  <code>{currentFile.content}</code>
                </pre>
              </>
            )}
          </section>
        </main>
      )}
    </div>
  );
}

export default App;
