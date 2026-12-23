"""Tests HTTP et MCP avec la bibliothèque standard Python 3.10+."""
import json
from urllib.request import Request, urlopen
from urllib.error import HTTPError

GATEWAY = 'http://127.0.0.1:9999'

def read(path):
    with urlopen(GATEWAY + path, timeout=15) as res:
        return res.read().decode('utf-8')

def mcp(port, operation):
    url = f'http://127.0.0.1:{port}/mcp'
    headers = {'Content-Type':'application/json', 'Accept':'application/json, text/event-stream'}

    def call(method, params, seq=None):
        msg = dict(jsonrpc='2.0', method=method, params=params)
        if seq:
            msg['id'] = seq
        req = Request(url, data=json.dumps(msg).encode(), headers=headers)
        with urlopen(req, timeout=12) as res:
            if 'Mcp-Session-Id' in res.headers:
                headers['Mcp-Session-Id'] = res.headers['Mcp-Session-Id']
            if not seq:
                return
            for line in res:
                raw = line.decode().strip().removeprefix('data:').strip()
                if raw.startswith('{'):
                    return json.loads(raw)['result']
        raise ValueError('Réponse MCP vide')

    hello = call('initialize', dict(protocolVersion='2025-06-18', capabilities={},
                 clientInfo={'name':'ebank-check','version':'1.0'}), 1)
    headers['MCP-Protocol-Version'] = hello['protocolVersion']
    call('notifications/initialized', {})
    names = [tool['name'] for tool in call('tools/list', {}, 2)['tools']]
    assert operation in names, names
    result = call('tools/call', {'name': operation, 'arguments': {}}, 3)
    assert not result.get('isError'), result
    print(f'MCP {port} OK', names)
    return json.loads(result['content'][0]['text'])

if __name__ == '__main__':
    clients = json.loads(read('/CUSTOMER-SERVICE/customers'))
    accounts = json.loads(read('/EBANK-SERVICE/accounts'))
    assert clients and accounts
    detail = json.loads(read('/EBANK-SERVICE/accounts/' + accounts[0]['id']))
    assert detail['customer']['name'] != 'Not Available'
    assert detail['customer']['id'] == detail['customerId']
    print('Gateway et OpenFeign OK', len(clients), 'clients,', len(accounts), 'comptes')
    assert len(mcp(8056,'getAllCustomers')) == len(clients)
    assert len(mcp(8057,'getAllBankAccounts')) == len(accounts)
    mode = read('/EBANK-BOT/mode')
    if mode == 'MCP':
        for action in ['chat', 'chatStream']:
            assert clients[0]['name'] in read('/EBANK-BOT/' + action + '?query=clients&conversationId=check')
        print('Chat et chatStream OK')
    else:
        print('Gemini configuré. Pas de requête payante dans ce test.')
    print('Tous les contrôles ont réussi.')
