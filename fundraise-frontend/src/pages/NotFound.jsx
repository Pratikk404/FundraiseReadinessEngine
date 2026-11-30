import { Link } from 'react-router-dom'
import { ArrowRight } from 'lucide-react'

export default function NotFound() {
  return (
    <div className="min-h-screen bg-gradient-to-br from-slate-50 via-white to-indigo-50/30 flex items-center justify-center px-4">
      <div className="text-center max-w-lg">
        <p className="text-sm font-semibold text-indigo-600 tracking-wider uppercase">404</p>
        <h1 className="text-4xl font-bold text-gray-900 mt-3 mb-4">Page not found</h1>
        <p className="text-gray-500 mb-8">
          The page you are looking for does not exist or has moved. Here are the pages people usually need.
        </p>
        <div className="flex flex-col sm:flex-row items-center justify-center gap-3">
          <Link to="/" className="btn-primary flex items-center gap-2">
            Back to home <ArrowRight className="w-4 h-4" />
          </Link>
          <Link
            to="/pricing"
            className="px-6 py-3 rounded-xl border border-gray-200 text-gray-700 font-medium hover:bg-white transition-colors"
          >
            View pricing
          </Link>
          <Link
            to="/login"
            className="px-6 py-3 rounded-xl border border-gray-200 text-gray-700 font-medium hover:bg-white transition-colors"
          >
            Log in
          </Link>
        </div>
      </div>
    </div>
  )
}
