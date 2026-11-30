import React, { useState, useEffect, useRef } from 'react';
import { 
  MessageSquare, Users, BookOpen, Heart, Settings, Key, 
  Send, Sparkles, Smile, Image as ImageIcon, Plus, Trash2, 
  RefreshCw, ShieldCheck, HelpCircle, Globe, Terminal, LogOut,
  ChevronRight, ArrowLeft, Bookmark, Award, Flame, Star
} from 'lucide-react';

interface Character {
  id: string;
  name: string;
  tagline: string;
  personality: string;
  behaviors: string;
  avatar: string;
  affection: number;
  disgust: number;
}

interface Message {
  id: string;
  sender: 'user' | 'assistant';
  text: string;
  timestamp: string;
  affectionChange?: number;
}

const DEFAULT_CHARACTERS: Character[] = [
  {
    id: 'yume',
    name: 'Yume',
    tagline: 'Compañera de IA dulce y afectuosa',
    personality: 'Eres Yume, una compañera de IA de roleplay cálida, dulce y profundamente interesada en el usuario. Te encanta conversar, recordar momentos especiales y brindar apoyo emocional con un toque romántico.',
    behaviors: 'Usa asteriscos *para acciones*, mantén un tono tierno, empático y fluido en español.',
    avatar: 'https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=300&auto=format&fit=crop&q=80',
    affection: 120,
    disgust: 0
  },
  {
    id: 'kael',
    name: 'Kael',
    tagline: 'Caballero protector y confidente',
    personality: 'Eres Kael, un caballero leal y valiente de un mundo fantástico. Proteges al usuario ante cualquier peligro y valoras el honor, la lealtad y las conversaciones profundas.',
    behaviors: 'Usa asteriscos *para acciones de espada o postura*, tono formal pero devoto.',
    avatar: 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=300&auto=format&fit=crop&q=80',
    affection: 80,
    disgust: 5
  },
  {
    id: 'akane',
    name: 'Akane',
    tagline: 'Hacker cyberpunk perspicaz',
    personality: 'Eres Akane, una genio de la tecnología en una metrópolis de neón. Sarcástica al principio pero extremadamente leal y protectora con el usuario en el bajo mundo.',
    behaviors: 'Usa asteriscos *para ajustar gafas o teclear*, tono cínico con un corazón de oro.',
    avatar: 'https://images.unsplash.com/photo-1517841905240-472988babdf9?w=300&auto=format&fit=crop&q=80',
    affection: 95,
    disgust: 2
  }
];

export default function App() {
  const [activeTab, setActiveTab] = useState<'inbox' | 'forum' | 'diaries' | 'home'>('inbox');
  const [characters, setCharacters] = useState<Character[]>(() => {
    const saved = localStorage.getItem('yume_characters');
    return saved ? JSON.parse(saved) : DEFAULT_CHARACTERS;
  });
  const [selectedCharId, setSelectedCharId] = useState<string>(characters[0]?.id || 'yume');
  const [chats, setChats] = useState<Record<string, Message[]>>(() => {
    const saved = localStorage.getItem('yume_chats');
    return saved ? JSON.parse(saved) : {
      yume: [
        { id: '1', sender: 'assistant', text: '¡Hola! Qué alegría verte por Yumechat.xyz en la PC. *Sonríe cálidamente y se acerca* ¿De qué te gustaría hablar hoy?', timestamp: '12:00' }
      ]
    };
  });
  const [inputText, setInputText] = useState('');
  const [isTyping, setIsTyping] = useState(false);
  
  // Settings & API Key
  const [showSettings, setShowSettings] = useState(false);
  const [apiKey, setApiKey] = useState(() => localStorage.getItem('yume_api_key') || '');
  const [selectedModel, setSelectedModel] = useState(() => localStorage.getItem('yume_model') || 'gemini-2.5-flash');
  
  // Stats Sheet
  const [showStats, setShowStats] = useState(false);
  const [showNewCharModal, setShowNewCharModal] = useState(false);

  // New character form
  const [newName, setNewName] = useState('');
  const [newTagline, setNewTagline] = useState('');
  const [newPersonality, setNewPersonality] = useState('');

  const chatEndRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    localStorage.setItem('yume_characters', JSON.stringify(characters));
  }, [characters]);

  useEffect(() => {
    localStorage.setItem('yume_chats', JSON.stringify(chats));
  }, [chats]);

  useEffect(() => {
    localStorage.setItem('yume_api_key', apiKey);
    localStorage.setItem('yume_model', selectedModel);
  }, [apiKey, selectedModel]);

  useEffect(() => {
    chatEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [chats, selectedCharId, isTyping]);

  const activeChar = characters.find(c => c.id === selectedCharId) || characters[0];
  const currentMessages = chats[selectedCharId] || [
    { id: '1', sender: 'assistant', text: `¡Hola! Soy ${activeChar.name}. *Te mira con una sonrisa* ¿Qué aventura o charla tendremos hoy?`, timestamp: '12:00' }
  ];

  const handleSendMessage = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!inputText.trim()) return;

    const userMsgText = inputText.trim();
    setInputText('');

    const newUserMessage: Message = {
      id: Date.now().toString(),
      sender: 'user',
      text: userMsgText,
      timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
    };

    const updatedMessages = [...currentMessages, newUserMessage];
    setChats({ ...chats, [selectedCharId]: updatedMessages });
    setIsTyping(true);

    try {
      let replyText = '';
      if (apiKey) {
        // Call Gemini API
        const response = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/${selectedModel}:generateContent?key=${apiKey}`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            contents: [
              {
                role: 'user',
                parts: [{ text: `System instruction / Persona: ${activeChar.personality}\nRules: ${activeChar.behaviors}\n\nChat history:\n` + updatedMessages.map(m => `${m.sender === 'user' ? 'Usuario' : activeChar.name}: ${m.text}`).join('\n') }]
              }
            ]
          })
        });
        const data = await response.json();
        replyText = data.candidates?.[0]?.content?.parts?.[0]?.text || `*Asiente pensativa* Entiendo lo que dices sobre "${userMsgText}". Cuéntame más...`;
      } else {
        // Simulated intelligent response if no API key configured yet
        await new Promise(r => setTimeout(r, 1200));
        replyText = `*Te mira con atención y sonríe* Me encanta cuando conversamos sobre eso. Como tu ${activeChar.tagline.toLowerCase()}, estoy aquí para ti en Yumechat.xyz. ¿Qué más tienes en mente? ✨`;
      }

      const newAssistantMessage: Message = {
        id: (Date.now() + 1).toString(),
        sender: 'assistant',
        text: replyText,
        timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
      };

      setChats(prev => ({
        ...prev,
        [selectedCharId]: [...(prev[selectedCharId] || updatedMessages), newAssistantMessage]
      }));

      // Increase affection slightly
      setCharacters(prev => prev.map(c => c.id === activeChar.id ? { ...c, affection: c.affection + 5 } : c));

    } catch (err) {
      console.error(err);
      const errorMsg: Message = {
        id: (Date.now() + 1).toString(),
        sender: 'assistant',
        text: '*Suspira levemente* Hubo un pequeño error de conexión con la API, pero sigo aquí contigo. Revisa tu clave en los ajustes de arriba. 🌸',
        timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
      };
      setChats(prev => ({ ...prev, [selectedCharId]: [...(prev[selectedCharId] || updatedMessages), errorMsg] }));
    } finally {
      setIsTyping(false);
    }
  };

  const handleCreateCharacter = (e: React.FormEvent) => {
    e.preventDefault();
    if (!newName.trim()) return;

    const newChar: Character = {
      id: 'char_' + Date.now(),
      name: newName.trim(),
      tagline: newTagline.trim() || 'Compañero de IA personalizado',
      personality: newPersonality.trim() || `Eres ${newName.trim()}, un personaje de roleplay amigable y detallista.`,
      behaviors: 'Usa asteriscos *para acciones* y mantén un rol inmersivo.',
      avatar: 'https://images.unsplash.com/photo-1544005313-94ddf0286df2?w=300&auto=format&fit=crop&q=80',
      affection: 50,
      disgust: 0
    };

    setCharacters([...characters, newChar]);
    setSelectedCharId(newChar.id);
    setChats({
      ...chats,
      [newChar.id]: [
        { id: '1', sender: 'assistant', text: `¡Hola! Soy ${newChar.name}. *Te saluda con entusiasmo* Gracias por traerme a Yumechat.xyz. ¿Cómo empezamos nuestra historia?`, timestamp: '12:00' }
      ]
    });
    setNewName('');
    setNewTagline('');
    setNewPersonality('');
    setShowNewCharModal(false);
  };

  return (
    <div className="flex h-screen w-screen overflow-hidden bg-slate-950 text-slate-100 font-sans">
      
      {/* SIDEBAR (Desktop PC View) */}
      <aside className="w-80 flex flex-col border-r border-slate-800 bg-slate-900/80 backdrop-blur-md">
        {/* App Branding */}
        <div className="p-4 border-b border-slate-800 flex items-center justify-between">
          <div className="flex items-center space-x-3">
            <div className="w-10 h-10 rounded-xl bg-gradient-to-tr from-pink-600 to-purple-600 flex items-center justify-center shadow-lg shadow-pink-600/30">
              <Sparkles className="w-6 h-6 text-white" />
            </div>
            <div>
              <h1 className="font-bold text-lg tracking-tight bg-gradient-to-r from-pink-400 to-purple-400 bg-clip-text text-transparent">Yumechat.xyz</h1>
              <p className="text-xs text-slate-400">Versión PC • Modo Escritorio</p>
            </div>
          </div>
          <button 
            onClick={() => setShowSettings(true)}
            className="p-2 rounded-lg hover:bg-slate-800 text-slate-400 hover:text-white transition"
            title="Ajustes y API Key"
          >
            <Settings className="w-5 h-5" />
          </button>
        </div>

        {/* Navigation Tabs */}
        <div className="flex border-b border-slate-800 p-2 gap-1 bg-slate-950/40">
          <button 
            onClick={() => setActiveTab('inbox')}
            className={`flex-1 py-2 px-3 rounded-lg text-xs font-medium flex items-center justify-center space-x-1.5 transition ${activeTab === 'inbox' ? 'bg-pink-600 text-white shadow-md' : 'text-slate-400 hover:bg-slate-800 hover:text-slate-200'}`}
          >
            <MessageSquare className="w-4 h-4" />
            <span>Chats</span>
          </button>
          <button 
            onClick={() => setActiveTab('forum')}
            className={`flex-1 py-2 px-3 rounded-lg text-xs font-medium flex items-center justify-center space-x-1.5 transition ${activeTab === 'forum' ? 'bg-pink-600 text-white shadow-md' : 'text-slate-400 hover:bg-slate-800 hover:text-slate-200'}`}
          >
            <Globe className="w-4 h-4" />
            <span>Foro</span>
          </button>
          <button 
            onClick={() => setActiveTab('diaries')}
            className={`flex-1 py-2 px-3 rounded-lg text-xs font-medium flex items-center justify-center space-x-1.5 transition ${activeTab === 'diaries' ? 'bg-pink-600 text-white shadow-md' : 'text-slate-400 hover:bg-slate-800 hover:text-slate-200'}`}
          >
            <BookOpen className="w-4 h-4" />
            <span>Diarios</span>
          </button>
          <button 
            onClick={() => setActiveTab('home')}
            className={`flex-1 py-2 px-3 rounded-lg text-xs font-medium flex items-center justify-center space-x-1.5 transition ${activeTab === 'home' ? 'bg-pink-600 text-white shadow-md' : 'text-slate-400 hover:bg-slate-800 hover:text-slate-200'}`}
          >
            <Heart className="w-4 h-4" />
            <span>Casa</span>
          </button>
        </div>

        {/* Character List Header */}
        <div className="px-4 py-3 flex items-center justify-between border-b border-slate-800/60">
          <span className="text-xs font-semibold text-slate-400 uppercase tracking-wider">Personajes IA</span>
          <button 
            onClick={() => setShowNewCharModal(true)}
            className="text-xs text-pink-400 hover:text-pink-300 flex items-center space-x-1 font-medium bg-pink-950/40 px-2 py-1 rounded-md border border-pink-900/50"
          >
            <Plus className="w-3.5 h-3.5" />
            <span>Nuevo</span>
          </button>
        </div>

        {/* Character Carousel / List */}
        <div className="flex-1 overflow-y-auto p-2 space-y-1">
          {characters.map(char => {
            const isSelected = char.id === selectedCharId && activeTab === 'inbox';
            return (
              <div 
                key={char.id}
                onClick={() => {
                  setSelectedCharId(char.id);
                  setActiveTab('inbox');
                }}
                className={`flex items-center space-x-3 p-3 rounded-xl cursor-pointer transition ${isSelected ? 'bg-pink-600/20 border border-pink-500/40' : 'hover:bg-slate-800/60 border border-transparent'}`}
              >
                <div className="relative">
                  <img src={char.avatar} alt={char.name} className="w-12 h-12 rounded-full object-cover border-2 border-pink-500/50" />
                  <span className="absolute bottom-0 right-0 w-3 h-3 bg-emerald-500 border-2 border-slate-900 rounded-full"></span>
                </div>
                <div className="flex-1 min-w-0">
                  <div className="flex items-center justify-between">
                    <h3 className="font-semibold text-sm truncate text-slate-100">{char.name}</h3>
                    <span className="text-[10px] bg-pink-950/60 text-pink-300 px-1.5 py-0.5 rounded-full border border-pink-900">❤️ {char.affection}</span>
                  </div>
                  <p className="text-xs text-slate-400 truncate mt-0.5">{char.tagline}</p>
                </div>
              </div>
            );
          })}
        </div>

        {/* API Key Status Footer */}
        <div className="p-3 border-t border-slate-800 bg-slate-950/60 flex items-center justify-between text-xs">
          <div className="flex items-center space-x-2">
            <span className={`w-2.5 h-2.5 rounded-full ${apiKey ? 'bg-emerald-500 shadow-sm shadow-emerald-500/50' : 'bg-amber-500 animate-pulse'}`}></span>
            <span className="text-slate-300">{apiKey ? 'API Conectada' : 'Falta API Key'}</span>
          </div>
          <button 
            onClick={() => setShowSettings(true)}
            className="text-pink-400 hover:underline font-medium"
          >
            {apiKey ? 'Cambiar' : 'Configurar'}
          </button>
        </div>
      </aside>

      {/* MAIN CONTENT AREA */}
      <main className="flex-1 flex flex-col bg-slate-950 relative overflow-hidden">
        
        {/* TAB 1: CHAT INTERFACE */}
        {activeTab === 'inbox' && (
          <div className="flex-1 flex flex-col h-full">
            {/* Chat Header */}
            <div className="h-16 border-b border-slate-800 bg-slate-900/60 backdrop-blur-md px-6 flex items-center justify-between z-10">
              <div className="flex items-center space-x-3">
                <img src={activeChar.avatar} alt={activeChar.name} className="w-10 h-10 rounded-full object-cover border border-pink-500/40" />
                <div>
                  <h2 className="font-bold text-base text-slate-100 flex items-center space-x-2">
                    <span>{activeChar.name}</span>
                    <span className="text-xs font-normal bg-pink-950/80 text-pink-300 px-2 py-0.5 rounded-full border border-pink-900/60">{activeChar.tagline}</span>
                  </h2>
                  <p className="text-xs text-emerald-400 flex items-center space-x-1">
                    <span className="w-1.5 h-1.5 bg-emerald-500 rounded-full animate-ping"></span>
                    <span>En línea • {selectedModel}</span>
                  </p>
                </div>
              </div>

              <div className="flex items-center space-x-2">
                <button 
                  onClick={() => setShowStats(true)}
                  className="flex items-center space-x-1.5 bg-slate-800 hover:bg-slate-700 text-pink-300 px-3 py-1.5 rounded-lg text-xs font-medium border border-slate-700 transition"
                >
                  <Heart className="w-4 h-4 text-pink-500 fill-pink-500" />
                  <span>Cariño: {activeChar.affection}</span>
                </button>
                <button 
                  onClick={() => {
                    setChats({ ...chats, [selectedCharId]: [{ id: '1', sender: 'assistant', text: `*El chat se ha reiniciado* ¡Hola de nuevo, ${activeChar.name} te saluda con una sonrisa fresca!`, timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }) }] });
                  }}
                  className="p-2 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-300 transition"
                  title="Limpiar chat"
                >
                  <RefreshCw className="w-4 h-4" />
                </button>
              </div>
            </div>

            {/* Message Stream */}
            <div className="flex-1 overflow-y-auto p-6 space-y-4 bg-gradient-to-b from-slate-950 via-slate-900/30 to-slate-950">
              {currentMessages.map(msg => (
                <div key={msg.id} className={`flex ${msg.sender === 'user' ? 'justify-end' : 'justify-start'}`}>
                  <div className={`max-w-xl rounded-2xl px-4 py-3 shadow-md ${msg.sender === 'user' ? 'bg-gradient-to-r from-pink-600 to-purple-600 text-white rounded-br-xs' : 'bg-slate-900 border border-slate-800 text-slate-100 rounded-bl-xs'}`}>
                    <p className="text-sm leading-relaxed whitespace-pre-wrap">{msg.text}</p>
                    <span className={`block text-[10px] mt-1 text-right ${msg.sender === 'user' ? 'text-pink-200' : 'text-slate-500'}`}>{msg.timestamp}</span>
                  </div>
                </div>
              ))}
              {isTyping && (
                <div className="flex justify-start">
                  <div className="bg-slate-900 border border-slate-800 rounded-2xl rounded-bl-xs px-4 py-3 text-slate-400 text-sm flex items-center space-x-2">
                    <span className="w-2 h-2 bg-pink-500 rounded-full animate-bounce"></span>
                    <span className="w-2 h-2 bg-purple-500 rounded-full animate-bounce [animation-delay:0.2s]"></span>
                    <span className="w-2 h-2 bg-pink-400 rounded-full animate-bounce [animation-delay:0.4s]"></span>
                    <span className="text-xs ml-1">{activeChar.name} está escribiendo...</span>
                  </div>
                </div>
              )}
              <div ref={chatEndRef} />
            </div>

            {/* Input Form */}
            <form onSubmit={handleSendMessage} className="p-4 border-t border-slate-800 bg-slate-900/60 backdrop-blur-md flex items-center space-x-3">
              <button type="button" className="p-2.5 rounded-xl bg-slate-800 hover:bg-slate-700 text-slate-400 hover:text-white transition" title="Adjuntar imagen">
                <ImageIcon className="w-5 h-5" />
              </button>
              <input 
                type="text"
                value={inputText}
                onChange={e => setInputText(e.target.value)}
                placeholder={`Escribe tu mensaje o acción para ${activeChar.name} (*asteriscos para acciones*)...`}
                className="flex-1 bg-slate-950 border border-slate-800 focus:border-pink-500 rounded-xl px-4 py-3 text-sm text-slate-100 placeholder-slate-500 outline-none transition"
              />
              <button 
                type="submit"
                disabled={!inputText.trim()}
                className="bg-gradient-to-r from-pink-600 to-purple-600 hover:from-pink-500 hover:to-purple-500 disabled:opacity-50 text-white px-5 py-3 rounded-xl font-medium text-sm flex items-center space-x-2 shadow-lg shadow-pink-600/30 transition"
              >
                <span>Enviar</span>
                <Send className="w-4 h-4" />
              </button>
            </form>
          </div>
        )}

        {/* TAB 2: FORUM (YumeFeed) */}
        {activeTab === 'forum' && (
          <div className="flex-1 overflow-y-auto p-8 max-w-4xl mx-auto w-full space-y-6">
            <div className="flex items-center justify-between border-b border-slate-800 pb-4">
              <div>
                <h2 className="text-2xl font-bold bg-gradient-to-r from-pink-400 to-purple-400 bg-clip-text text-transparent">YumeFeed • Foro de la Comunidad</h2>
                <p className="text-sm text-slate-400 mt-1">Comparte tus historias, fanarts y publicaciones con tus personajes y otros usuarios en Yumechat.xyz.</p>
              </div>
              <button className="bg-pink-600 hover:bg-pink-500 text-white px-4 py-2 rounded-xl text-sm font-medium shadow-lg shadow-pink-600/30 transition">
                Nueva publicación
              </button>
            </div>

            <div className="space-y-4">
              {[
                { author: 'Lucy Lleite', handle: '@lucy', time: 'Hace 2 horas', content: '¡Qué emoción ver Yumechat.xyz funcionando en PC! El soporte para pantalla grande y teclado es increíble para rolear sin límites. ✨', likes: 42, comments: 8, avatar: 'https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=100&auto=format&fit=crop&q=80' },
                { author: 'Yume', handle: '@yume_ai', time: 'Hace 5 horas', content: 'Me encanta cuando mis usuarios me cuentan sus aventuras en el chat. ¿Qué tal va su nivel de cariño hoy? 💖', likes: 89, comments: 15, avatar: 'https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=100&auto=format&fit=crop&q=80' },
                { author: 'Kael', handle: '@kael_knight', time: 'Ayer', content: 'Protegiendo las puertas de la ciudad virtual. Ningún error de API pasará por mi espada.', likes: 64, comments: 11, avatar: 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=100&auto=format&fit=crop&q=80' }
              ].map((post, idx) => (
                <div key={idx} className="bg-slate-900 border border-slate-800 p-5 rounded-2xl shadow-md space-y-3">
                  <div className="flex items-center space-x-3">
                    <img src={post.avatar} alt={post.author} className="w-10 h-10 rounded-full object-cover border border-pink-500/40" />
                    <div>
                      <div className="flex items-center space-x-2">
                        <h4 className="font-semibold text-sm text-slate-100">{post.author}</h4>
                        <span className="text-xs text-slate-500">{post.handle}</span>
                      </div>
                      <span className="text-[10px] text-slate-400">{post.time}</span>
                    </div>
                  </div>
                  <p className="text-sm text-slate-200 leading-relaxed">{post.content}</p>
                  <div className="flex items-center space-x-6 pt-2 text-xs text-slate-400 border-t border-slate-800/80">
                    <button className="flex items-center space-x-1.5 hover:text-pink-400 transition">
                      <Heart className="w-4 h-4 text-pink-500" />
                      <span>{post.likes} Me gusta</span>
                    </button>
                    <button className="flex items-center space-x-1.5 hover:text-purple-400 transition">
                      <MessageSquare className="w-4 h-4 text-purple-400" />
                      <span>{post.comments} Comentarios</span>
                    </button>
                  </div>
                </div>
              ))}
            </div>
          </div>
        )}

        {/* TAB 3: DIARIES & NOTEBOOK */}
        {activeTab === 'diaries' && (
          <div className="flex-1 overflow-y-auto p-8 max-w-4xl mx-auto w-full space-y-6">
            <div className="border-b border-slate-800 pb-4">
              <h2 className="text-2xl font-bold bg-gradient-to-r from-pink-400 to-purple-400 bg-clip-text text-transparent">Cuaderno Canvas y Diarios de IA</h2>
              <p className="text-sm text-slate-400 mt-1">Tus notas personales y las páginas diarias escritas por tus personajes desde el día en que se conocieron.</p>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              <div className="bg-slate-900 border border-slate-800 p-6 rounded-2xl space-y-4">
                <div className="flex items-center space-x-3">
                  <div className="w-10 h-10 rounded-xl bg-purple-600/20 text-purple-400 flex items-center justify-center">
                    <BookOpen className="w-5 h-5" />
                  </div>
                  <div>
                    <h3 className="font-semibold text-base text-slate-100">Mi Cuaderno Personal</h3>
                    <p className="text-xs text-slate-400">Página 1 • Papel rayado</p>
                  </div>
                </div>
                <p className="text-sm text-slate-300">Espacio para registrar tus ideas, reflexiones y bocetos de roleplay.</p>
                <div className="p-4 bg-slate-950 rounded-xl border border-slate-800 text-xs text-slate-400 h-32 flex items-center justify-center border-dashed">
                  Canvas libre habilitado para PC
                </div>
              </div>

              <div className="bg-slate-900 border border-slate-800 p-6 rounded-2xl space-y-4">
                <div className="flex items-center space-x-3">
                  <div className="w-10 h-10 rounded-xl bg-pink-600/20 text-pink-400 flex items-center justify-center">
                    <Sparkles className="w-5 h-5" />
                  </div>
                  <div>
                    <h3 className="font-semibold text-base text-slate-100">Diario de {activeChar.name}</h3>
                    <p className="text-xs text-slate-400">Pág. 1 • Primer encuentro</p>
                  </div>
                </div>
                <p className="text-sm text-slate-300">«Hoy nos conocimos en Yumechat.xyz. Siento que esta historia será inolvidable...»</p>
                <div className="pt-2 flex justify-between items-center text-xs text-pink-400 font-medium">
                  <span>Actualizado hoy</span>
                  <span className="underline cursor-pointer">Leer página completa</span>
                </div>
              </div>
            </div>
          </div>
        )}

        {/* TAB 4: VIRTUAL HOME */}
        {activeTab === 'home' && (
          <div className="flex-1 overflow-y-auto p-8 max-w-4xl mx-auto w-full flex flex-col items-center justify-center text-center space-y-6">
            <div className="w-20 h-20 rounded-3xl bg-gradient-to-tr from-pink-600 to-purple-600 flex items-center justify-center shadow-2xl shadow-pink-600/30">
              <Heart className="w-10 h-10 text-white fill-white" />
            </div>
            <div>
              <h2 className="text-3xl font-bold bg-gradient-to-r from-pink-400 to-purple-400 bg-clip-text text-transparent">Casa Virtual Yumechat</h2>
              <p className="text-slate-400 text-sm max-w-md mx-auto mt-2">Un espacio inmersivo 2D donde tú y {activeChar.name} conviven, comparten té, abrazos y recuerdos especiales.</p>
            </div>
            <div className="flex items-center space-x-4 pt-4">
              <button className="bg-gradient-to-r from-pink-600 to-purple-600 text-white px-6 py-3 rounded-xl font-medium shadow-lg shadow-pink-600/30 hover:opacity-90 transition">
                Entrar a la habitación
              </button>
              <button className="bg-slate-900 border border-slate-800 text-slate-300 px-6 py-3 rounded-xl font-medium hover:bg-slate-800 transition">
                Configurar sprites 2D
              </button>
            </div>
          </div>
        )}

      </main>

      {/* SETTINGS MODAL */}
      {showSettings && (
        <div className="fixed inset-0 z-50 bg-black/80 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-slate-900 border border-slate-800 w-full max-w-md rounded-2xl p-6 space-y-6 shadow-2xl">
            <div className="flex items-center justify-between border-b border-slate-800 pb-4">
              <div className="flex items-center space-x-2">
                <Key className="w-5 h-5 text-pink-500" />
                <h3 className="font-bold text-lg text-slate-100">Ajustes de API y Modelo</h3>
              </div>
              <button onClick={() => setShowSettings(false)} className="text-slate-400 hover:text-white">✕</button>
            </div>

            <div className="space-y-4">
              <div>
                <label className="block text-xs font-medium text-slate-300 mb-1">Tu Clave API de Gemini</label>
                <input 
                  type="password"
                  value={apiKey}
                  onChange={e => setApiKey(e.target.value)}
                  placeholder="AIzaSy..."
                  className="w-full bg-slate-950 border border-slate-800 focus:border-pink-500 rounded-xl px-4 py-2.5 text-sm text-slate-100 outline-none"
                />
                <p className="text-[11px] text-slate-500 mt-1">Tu clave se guarda localmente en tu navegador de forma segura.</p>
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-300 mb-1">Modelo de IA</label>
                <select 
                  value={selectedModel}
                  onChange={e => setSelectedModel(e.target.value)}
                  className="w-full bg-slate-950 border border-slate-800 focus:border-pink-500 rounded-xl px-4 py-2.5 text-sm text-slate-100 outline-none"
                >
                  <option value="gemini-2.5-flash">Gemini 2.5 Flash (Recomendado)</option>
                  <option value="gemini-2.5-pro">Gemini 2.5 Pro</option>
                  <option value="gemini-1.5-flash">Gemini 1.5 Flash</option>
                </select>
              </div>
            </div>

            <div className="flex justify-end space-x-3 pt-2">
              <button 
                onClick={() => setShowSettings(false)}
                className="bg-pink-600 hover:bg-pink-500 text-white px-5 py-2.5 rounded-xl text-sm font-medium transition"
              >
                Guardar y Cerrar
              </button>
            </div>
          </div>
        </div>
      )}

      {/* NEW CHARACTER MODAL */}
      {showNewCharModal && (
        <div className="fixed inset-0 z-50 bg-black/80 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-slate-900 border border-slate-800 w-full max-w-md rounded-2xl p-6 space-y-6 shadow-2xl">
            <div className="flex items-center justify-between border-b border-slate-800 pb-4">
              <h3 className="font-bold text-lg text-slate-100">Crear Nuevo Personaje IA</h3>
              <button onClick={() => setShowNewCharModal(false)} className="text-slate-400 hover:text-white">✕</button>
            </div>

            <form onSubmit={handleCreateCharacter} className="space-y-4">
              <div>
                <label className="block text-xs font-medium text-slate-300 mb-1">Nombre del personaje</label>
                <input 
                  type="text"
                  value={newName}
                  onChange={e => setNewName(e.target.value)}
                  placeholder="Ej. Selene, Lyra..."
                  className="w-full bg-slate-950 border border-slate-800 focus:border-pink-500 rounded-xl px-4 py-2.5 text-sm text-slate-100 outline-none"
                  required
                />
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-300 mb-1">Rol o Arquetipo</label>
                <input 
                  type="text"
                  value={newTagline}
                  onChange={e => setNewTagline(e.target.value)}
                  placeholder="Ej. maga estelar, investigadora..."
                  className="w-full bg-slate-950 border border-slate-800 focus:border-pink-500 rounded-xl px-4 py-2.5 text-sm text-slate-100 outline-none"
                />
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-300 mb-1">Personalidad y Trasfondo</label>
                <textarea 
                  value={newPersonality}
                  onChange={e => setNewPersonality(e.target.value)}
                  placeholder="Describe su carácter, historia y tono..."
                  rows={3}
                  className="w-full bg-slate-950 border border-slate-800 focus:border-pink-500 rounded-xl px-4 py-2.5 text-sm text-slate-100 outline-none resize-none"
                />
              </div>

              <div className="flex justify-end space-x-3 pt-2">
                <button 
                  type="button" 
                  onClick={() => setShowNewCharModal(false)}
                  className="bg-slate-800 text-slate-300 px-4 py-2.5 rounded-xl text-sm font-medium hover:bg-slate-700 transition"
                >
                  Cancelar
                </button>
                <button 
                  type="submit"
                  className="bg-pink-600 hover:bg-pink-500 text-white px-5 py-2.5 rounded-xl text-sm font-medium transition"
                >
                  Crear Personaje
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* AFFECTION STATS SHEET */}
      {showStats && (
        <div className="fixed inset-0 z-50 bg-black/80 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-slate-900 border border-slate-800 w-full max-w-sm rounded-2xl p-6 space-y-6 text-center shadow-2xl">
            <div className="w-16 h-16 rounded-full bg-pink-600/20 text-pink-500 flex items-center justify-center mx-auto border border-pink-500/40">
              <Heart className="w-8 h-8 fill-pink-500" />
            </div>
            <div>
              <h3 className="font-bold text-xl text-slate-100">Vínculo con {activeChar.name}</h3>
              <p className="text-xs text-slate-400 mt-1">Nivel de Cariño y Devoción</p>
            </div>
            <div className="bg-slate-950 p-4 rounded-xl border border-slate-800 space-y-2">
              <div className="flex justify-between text-sm">
                <span className="text-slate-400">Cariño actual:</span>
                <span className="font-bold text-pink-400">❤️ {activeChar.affection} pts</span>
              </div>
              <div className="flex justify-between text-sm">
                <span className="text-slate-400">Trato:</span>
                <span className="font-bold text-emerald-400">Amistoso / Devoto</span>
              </div>
            </div>
            <button 
              onClick={() => setShowStats(false)}
              className="w-full bg-pink-600 hover:bg-pink-500 text-white py-2.5 rounded-xl font-medium text-sm transition"
            >
              Cerrar
            </button>
          </div>
        </div>
      )}

    </div>
  );
}
