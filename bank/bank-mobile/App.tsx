import { StatusBar } from 'expo-status-bar';
import { useState } from 'react';
import { Alert } from 'react-native';
import { bankApi, LoginResult } from './src/api';
import HomeScreen from './src/HomeScreen';
import LoginScreen from './src/LoginScreen';
import PayScreen from './src/PayScreen';

// The app has only three screens, so a simple "which screen" state is enough (no navigation library).
// The login token is kept only in memory: closing the app logs the user out.
export default function App() {
  const [login, setLogin] = useState<LoginResult | null>(null);
  const [screen, setScreen] = useState<'home' | 'pay'>('home');

  function loggedIn(result: LoginResult) {
    setLogin(result);
    setScreen('home');
  }

  function logout() {
    if (login) {
      bankApi.logout(login.token).catch(() => {}); // the token expires on its own anyway
    }
    setLogin(null);
  }

  function sessionExpired() {
    setLogin(null);
    Alert.alert('Sesija je istekla', 'Prijavite se ponovo.');
  }

  let content;
  if (!login) {
    content = <LoginScreen onLoggedIn={loggedIn} />;
  } else if (screen === 'pay') {
    content = <PayScreen token={login.token} onDone={() => setScreen('home')} onSessionExpired={sessionExpired} />;
  } else {
    content = (
      <HomeScreen
        token={login.token}
        name={login.name}
        onPay={() => setScreen('pay')}
        onLogout={logout}
        onSessionExpired={sessionExpired}
      />
    );
  }

  return (
    <>
      {content}
      <StatusBar style="dark" />
    </>
  );
}
