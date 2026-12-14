// Composition root of the payment screens: it builds the use cases on the browser's HTTP client and binds whichever
// payment view the screen has. accounts/ui/accounts.js, loaded by the same screens, keeps visitors out and fills the
// top bar. The binders are tested in test/commerce/checkout-screens.test.js and transaction-screens.test.js; this file
// only joins them to the browser.
import { http, navigate } from '../../shared/ui/browser.js';
import { showMessage } from '../../shared/ui/forms.js';
import { createCommerceApi } from '../infrastructure/commerce-api.js';
import { createCheckout } from '../application/checkout.js';
import { createTransactions } from '../application/transactions.js';
import {
  bindPaymentCancelled, bindPaymentFailed, bindPaymentProcessing, bindPaymentSuccessful, bindPurchaseConfirmation,
  bindPurchaseHistory,
} from './checkout-screens.js';
import {
  bindPricingManagement, bindPurchasesManagement, bindTransactionDetails, bindTransactionManagement,
} from './transaction-screens.js';

const api = createCommerceApi(http);
const checkout = createCheckout({ api });
const transactions = createTransactions({ api });
const find = selector => document.querySelector(selector);
const query = Object.fromEntries(new URLSearchParams(window.location.search));

async function start() {
  const confirmation = find('[data-view=checkout]');
  if (confirmation) await bindPurchaseConfirmation(confirmation, { checkout, kind: query.kind, id: query.id, document, navigate });
  const processing = find('[data-view=processing]');
  if (processing) await bindPaymentProcessing(processing, { checkout, purchase: query.purchase, document, navigate });
  const successful = find('[data-view=successful]');
  if (successful) await bindPaymentSuccessful(successful, { checkout, purchase: query.purchase, document, navigate });
  const failed = find('[data-view=failed]');
  if (failed) await bindPaymentFailed(failed, { checkout, purchase: query.purchase, document, navigate });
  const cancelled = find('[data-view=cancelled]');
  if (cancelled) bindPaymentCancelled(cancelled, { kind: query.kind, id: query.id, document });
  const purchases = find('[data-list=purchases]');
  if (purchases) await bindPurchaseHistory(purchases, { checkout, document });
  const all = find('[data-view=transactions]');
  if (all) await bindTransactionManagement(all, { transactions, document });
  const one = find('[data-view=transaction]');
  if (one) await bindTransactionDetails(one, { transactions, id: query.id, document, confirm: text => window.confirm(text) });
  const bought = find('[data-list=bought]');
  if (bought) await bindPurchasesManagement(bought, { transactions, document });
  const prices = find('[data-list=prices]');
  if (prices) await bindPricingManagement(prices, { transactions, document });
}

start().catch(error => {
  if (error.status === 401) return; // accounts.js sends the visitor to sign in
  showMessage(find('main') ?? document.body, error.message, document);
});
