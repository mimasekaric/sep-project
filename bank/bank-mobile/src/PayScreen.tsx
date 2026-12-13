import { CameraView, useCameraPermissions } from 'expo-camera';
import { useState } from 'react';
import { ActivityIndicator, Pressable, Text, TextInput, View } from 'react-native';
import { BankError, bankApi, formatAccount, formatMoney, QrPayResult, QrPreview } from './api';
import { colors, common } from './styles';

interface Props {
  token: string;
  onDone: () => void;
  onSessionExpired: () => void;
}

// scan -> confirm -> result
type Step = 'scan' | 'confirm' | 'result';

export default function PayScreen({ token, onDone, onSessionExpired }: Props) {
  const [permission, requestPermission] = useCameraPermissions();
  const [step, setStep] = useState<Step>('scan');
  const [qrText, setQrText] = useState('');
  const [preview, setPreview] = useState<QrPreview | null>(null);
  const [result, setResult] = useState<QrPayResult | null>(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [showPaste, setShowPaste] = useState(false);

  function handleError(e: unknown) {
    if (e instanceof BankError && e.status === 401) {
      onSessionExpired();
      return;
    }
    setError(e instanceof BankError ? e.message : 'Greška.');
  }

  // The camera keeps reporting the same code many times a second, so "busy" makes sure
  // only the first one is sent to the bank.
  async function scanned(text: string) {
    if (busy) {
      return;
    }
    setBusy(true);
    setError('');
    try {
      // The bank checks the code (IPS format, payee, amount) and finds the payment
      setPreview(await bankApi.preview(token, text));
      setQrText(text);
      setStep('confirm');
    } catch (e) {
      handleError(e);
    } finally {
      setBusy(false);
    }
  }

  async function pay() {
    setBusy(true);
    setError('');
    try {
      setResult(await bankApi.pay(token, qrText));
      setStep('result');
    } catch (e) {
      handleError(e);
    } finally {
      setBusy(false);
    }
  }

  if (step === 'scan') {
    return (
      <View style={common.screen}>
        <Text style={common.title}>Skeniraj QR kod</Text>

        {permission === null && <ActivityIndicator size="large" />}

        {permission !== null && !permission.granted && (
          <View style={common.card}>
            <Text style={[common.value, { marginBottom: 12 }]}>Za skeniranje je potrebna kamera.</Text>
            <Pressable style={common.button} onPress={requestPermission}>
              <Text style={common.buttonText}>Dozvoli kameru</Text>
            </Pressable>
          </View>
        )}

        {permission?.granted && !showPaste && (
          <View style={{ height: 320, borderRadius: 12, overflow: 'hidden', marginBottom: 16 }}>
            <CameraView
              style={{ flex: 1 }}
              facing="back"
              barcodeScannerSettings={{ barcodeTypes: ['qr'] }}
              onBarcodeScanned={busy ? undefined : (scan) => scanned(scan.data)}
            />
          </View>
        )}

        {busy && <ActivityIndicator size="large" style={{ marginBottom: 12 }} />}
        {error !== '' && <Text style={common.error}>{error}</Text>}

        {/* Without a camera (e.g. emulator): paste the text shown under the QR code on the bank page */}
        {showPaste ? (
          <View>
            <TextInput
              style={[common.input, { height: 100 }]}
              multiline
              placeholder="K:PR|V:01|C:1|R:..."
              autoCapitalize="none"
              value={qrText}
              onChangeText={setQrText}
            />
            <Pressable
              style={[common.button, (busy || qrText.trim() === '') && common.buttonDisabled]}
              disabled={busy || qrText.trim() === ''}
              onPress={() => scanned(qrText.trim())}
            >
              <Text style={common.buttonText}>Nastavi</Text>
            </Pressable>
          </View>
        ) : (
          <Pressable style={common.secondaryButton} onPress={() => setShowPaste(true)}>
            <Text style={common.secondaryButtonText}>Unesi tekst koda ručno</Text>
          </Pressable>
        )}

        <Pressable style={common.secondaryButton} onPress={onDone}>
          <Text style={common.secondaryButtonText}>Nazad</Text>
        </Pressable>
      </View>
    );
  }

  if (step === 'confirm' && preview) {
    return (
      <View style={common.screen}>
        <Text style={common.title}>Potvrda plaćanja</Text>
        <View style={common.card}>
          <Text style={common.label}>Primalac</Text>
          <Text style={common.value}>{preview.payeeName}</Text>
          <Text style={common.value}>{formatAccount(preview.payeeAccount)}</Text>
          <Text style={common.label}>Svrha</Text>
          <Text style={common.value}>{preview.purpose}</Text>
          <Text style={common.label}>Iznos</Text>
          <Text style={[common.value, { fontSize: 24, fontWeight: 'bold' }]}>{formatMoney(preview.amountRsd)} RSD</Text>
          <Text style={common.label}>Sa računa</Text>
          <Text style={common.value}>
            {formatAccount(preview.payerAccount)} (stanje {formatMoney(preview.payerBalance)} RSD)
          </Text>
        </View>

        {error !== '' && <Text style={common.error}>{error}</Text>}

        <Pressable style={[common.button, busy && common.buttonDisabled]} disabled={busy} onPress={pay}>
          <Text style={common.buttonText}>{busy ? 'Plaćanje...' : 'Plati'}</Text>
        </Pressable>
        <Pressable style={common.secondaryButton} disabled={busy} onPress={onDone}>
          <Text style={common.secondaryButtonText}>Odustani</Text>
        </Pressable>
      </View>
    );
  }

  // step === 'result'
  const paid = result?.status === 'RESERVED';
  let message = 'Plaćanje je uspešno.';
  if (result?.status === 'DECLINED') {
    message = 'Plaćanje je odbijeno: nema dovoljno sredstava na računu.';
  } else if (result?.status === 'EXPIRED') {
    message = 'Vreme za plaćanje ovog QR koda je isteklo.';
  }

  return (
    <View style={common.screen}>
      <Text style={[common.title, { color: paid ? colors.success : colors.error }]}>
        {paid ? 'Uspešno' : 'Neuspešno'}
      </Text>
      <View style={common.card}>
        <Text style={common.value}>{message}</Text>
        {result && (
          <>
            <Text style={common.label}>Iznos</Text>
            <Text style={common.value}>{formatMoney(result.amountRsd)} RSD</Text>
            <Text style={common.label}>Novo stanje</Text>
            <Text style={common.value}>{formatMoney(result.balance)} RSD</Text>
          </>
        )}
      </View>
      <Pressable style={common.button} onPress={onDone}>
        <Text style={common.buttonText}>Početna</Text>
      </Pressable>
    </View>
  );
}
