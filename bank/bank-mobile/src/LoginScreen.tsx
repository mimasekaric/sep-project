import { useState } from 'react';
import { Pressable, Text, TextInput, View } from 'react-native';
import { BankError, bankApi, LoginResult } from './api';
import { common } from './styles';

interface Props {
  onLoggedIn: (login: LoginResult) => void;
}

export default function LoginScreen({ onLoggedIn }: Props) {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  async function login() {
    setError('');
    setLoading(true);
    try {
      const result = await bankApi.login(username.trim(), password);
      setPassword('');
      onLoggedIn(result);
    } catch (e) {
      setError(e instanceof BankError ? e.message : 'Greška pri prijavi.');
    } finally {
      setLoading(false);
    }
  }

  const canLogin = username.trim() !== '' && password !== '' && !loading;

  return (
    <View style={common.screen}>
      <Text style={common.title}>Acquirer banka</Text>
      <Text style={[common.value, { marginBottom: 16 }]}>Prijava u mobilno bankarstvo</Text>

      <TextInput
        style={common.input}
        placeholder="Korisničko ime"
        autoCapitalize="none"
        autoCorrect={false}
        value={username}
        onChangeText={setUsername}
      />
      <TextInput
        style={common.input}
        placeholder="Lozinka"
        secureTextEntry
        value={password}
        onChangeText={setPassword}
        onSubmitEditing={() => canLogin && login()}
      />

      {error !== '' && <Text style={common.error}>{error}</Text>}

      <Pressable style={[common.button, !canLogin && common.buttonDisabled]} disabled={!canLogin} onPress={login}>
        <Text style={common.buttonText}>{loading ? 'Prijava...' : 'Prijavi se'}</Text>
      </Pressable>
    </View>
  );
}
