# MeetUs Video Call Prototype

A native Android 1-to-1 video-calling application prototype built with **Kotlin** and integrated with the **Jitsi Meet SDK**.

---

## 🚀 How to Run the App

To run this app on your physical device, follow the steps below.

### Step 1: Connect your device via ADB Wireless Debugging
You have already successfully paired your device using `adb pair`. Now, you need to connect to it.

1. Look at your device's **Wireless debugging** settings screen.
2. Find the port number under **IP address & Port** (e.g., `192.168.1.4:38921`). 
   *Note: This port is usually different from the pairing port you used earlier.*
3. In your terminal, run the connect command with the new port:
   ```bash
   adb connect 192.168.1.4:<PORT>
   ```
4. Verify the connection by running:
   ```bash
   adb devices
   ```
   You should see your device listed as `device` (instead of empty or unauthorized).

---

### Step 2: Open and Run via Android Studio (Recommended)

Using **Android Studio** is the simplest way to run this Kotlin app because it automatically handles the Gradle synchronization, JDK configuration, and device deployment.

1. **Launch Android Studio**.
2. Click **File > Open** (or **Import Project**).
3. Navigate to and select the root directory of this project: `c:\Users\erapr\OneDrive\Documents\GitHub\MeetUs`.
4. Click **OK** to open.
5. Android Studio will automatically start importing the Gradle project and download the required dependencies (including Gradle 8.2 and the Jitsi Meet SDK). 
   *Note: Since the repository is missing the `gradlew` script, Android Studio will automatically generate it or prompt you to configure the wrapper.*
6. Once the build finishes syncing successfully:
   * Select your connected device in the dropdown menu at the top toolbar.
   * Click the **Run** button (the green play arrow `▶` or press `Shift + F10`).

---

### Step 3: Run via Command Line (Alternative)

If you prefer to build and install using the command line:

1. Make sure you have Gradle installed globally, or let Android Studio generate the Gradle wrapper files (`gradlew` and `gradlew.bat`) upon import.
2. Build the debug APK:
   ```bash
   ./gradlew assembleDebug
   ```
3. Install and run the app directly on your connected device:
   ```bash
   ./gradlew installDebug
   ```
