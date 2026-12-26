# Kith 2.0
Push to GitHub (main) -> Actions builds `Kith-apk` (app-debug.apk) -> sideload.
Open Kith, follow the setup screen to make it your Home app (Huawei: Settings > Apps > Default apps > Home screen).

Terminal "Mode: Termux": install Termux (F-Droid/GitHub), run
  mkdir -p ~/.termux && echo "allow-external-apps=true" >> ~/.termux/termux.properties
restart Termux, then allow Kith "Run commands in Termux environment".

Codehub runs Python 3.11 built into the app (Chaquopy). Use the Run button.
