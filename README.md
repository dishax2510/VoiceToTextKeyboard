# VoiceToTextKeyboard  

A custom Android keyboard (IME) that enables text input through voice transcription. Built in Android Studio as part of a technical assessment project.  

## Features  
- Custom Input Method Editor (IME)  
- Minimal keyboard interface with a single microphone button  
- Converts speech to text using Android’s SpeechRecognizer API  
- Works on Android emulators and real devices  
- Lightweight and easy to integrate  

## Project Structure  
VoiceToTextKeyboard/
├── app/ # Main Android app module
│ ├── src/ # Kotlin/Java source code and resources
│ ├── build.gradle.kts # Module Gradle config
├── build.gradle.kts # Project Gradle config
├── settings.gradle.kts # Project settings
└── README.md # Project documentation

### Prerequisites  
- Android Studio (latest stable version)  
- Android Emulator or a real Android device (Android 8.0+)  

### Installation  
1. Clone this repository  
   ```bash
   git clone https://github.com/dishax2510/VoiceToTextKeyboard.git
Open the project in Android Studio

Build & run the app on an emulator or physical device

Enabling the Keyboard
Open Settings > System > Languages & input > On-screen keyboard > Manage keyboards

Toggle VoiceToTextKeyboard ON

Open any text field → Tap the keyboard icon in the navigation bar → Select VoiceToTextKeyboard

Usage
Tap the microphone button

Speak clearly into the microphone

Your speech will be transcribed into text inside the focused input field

⚠️ Common Issues
If the keyboard doesn’t appear, check that it is enabled in Manage Keyboards

Voice input requires Google Speech services (make sure the emulator/device has it installed)

Add microphone permission in AndroidManifest.xml if not already present:


<uses-permission android:name="android.permission.RECORD_AUDIO"/>
