import { useEffect, useState } from 'react';
import { ActivityIndicator, Pressable, Text, View } from 'react-native';
import { Account, BankError, bankApi, formatAccount, formatMoney } from './api';
import { common } from './styles';

interface Props {
  token: string;
  name: string;
  onPay: () => void;
  onLogout: () => void;
  onSessionExpired: () => void;
}

export default function HomeScreen({ token, name, onPay, onLogout, onSessionExpired }: Props) {
  const [accounts, setAccounts] = useState<Account[] | null>(null);
  const [error, setError] = useState('');

  // Load the accounts every time this screen is shown (the balance changes after a payment)
  useEffect(() => {
    bankApi
      .accounts(token)
      .then(setAccounts)
      .catch((e) => {
        if (e instanceof BankError && e.status === 401) {
          onSessionExpired();
        } else {
          setError(e instanceof BankError ? e.message : 'Greška.');
        }
      });
  }, [token]);

  return (
    <View style={common.screen}>
      <Text style={common.title}>Zdravo, {name}</Text>

      {accounts === null && error === '' && <ActivityIndicator size="large" />}
      {error !== '' && <Text style={common.error}>{error}</Text>}

      {accounts?.map((account) => (
        <View key={account.accountNumber} style={common.card}>
          <Text style={common.label}>Račun</Text>
          <Text style={common.value}>{formatAccount(account.accountNumber)}</Text>
          <Text style={common.label}>Stanje</Text>
          <Text style={[common.value, { fontSize: 22, fontWeight: 'bold' }]}>
            {formatMoney(account.balance)} {account.currency}
          </Text>
        </View>
      ))}

      <Pressable style={common.button} onPress={onPay}>
        <Text style={common.buttonText}>Plati QR kodom</Text>
      </Pressable>
      <Pressable style={common.secondaryButton} onPress={onLogout}>
        <Text style={common.secondaryButtonText}>Odjavi se</Text>
      </Pressable>
    </View>
  );
}
